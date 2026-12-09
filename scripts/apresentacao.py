#!/usr/bin/env python3
"""Smoke da apresentação ao vivo: roda o roteiro de execução em fases, avançando por tecla.

Uso (na raiz do projeto ou em qualquer pasta, o script se localiza sozinho):
    python3 scripts/apresentacao.py              # roteiro completo, pausa antes de cada passo
    python3 scripts/apresentacao.py --preparar   # antes da apresentação: build, imagens e dependências
    python3 scripts/apresentacao.py --fase 5     # começa na fase 5
    python3 scripts/apresentacao.py --listar     # lista as fases
    python3 scripts/apresentacao.py --auto       # sem pausas (ensaio)
    python3 scripts/apresentacao.py --completo   # mostra a saída inteira dos comandos, sem filtro
No Windows: py scripts\\apresentacao.py (ou python). Requer Python 3.8+ e Docker com Compose.

Teclas: [espaço]/[enter] executa o passo · [p] pula · [r] repete (depois de falha) · [q] sai.
Ctrl+C durante um comando interrompe só aquele comando.
"""
import argparse
import decimal
import json
import os
import re
import shutil
import subprocess
import tempfile
import sys
import time
import urllib.error
import urllib.request
import webbrowser
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
BASE = "http://localhost:8080"
DATA = "2027-03-10"
LOGS = RAIZ / "target" / "apresentacao"
CARGA_ENV = {"SPRING_PROFILES_ACTIVE": "carga"}
CARGA = ["docker", "compose", "-p", "agendafacil-carga"]

# ---------------------------------------------------------------- terminal

if os.name == "nt":
    os.system("")  # liga as cores ANSI no console do Windows
try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except Exception:
    pass

COR = sys.stdout.isatty() and not os.environ.get("NO_COLOR")


def c(cod, txt):
    return f"\033[{cod}m{txt}\033[0m" if COR else txt


verde = lambda t: c("32", t)
vermelho = lambda t: c("31", t)
amarelo = lambda t: c("33", t)
ciano = lambda t: c("36", t)
cinza = lambda t: c("90", t)
negrito = lambda t: c("1", t)

if os.name == "nt":
    import msvcrt

    def _limpar_buffer():
        while msvcrt.kbhit():
            msvcrt.getwch()

    def _ler_tecla():
        ch = msvcrt.getwch()
        if ch in ("\x00", "\xe0"):  # setas e teclas de função: descarta
            msvcrt.getwch()
            return ""
        if ch == "\x03":
            raise KeyboardInterrupt
        return ch
else:
    import termios
    import tty

    def _limpar_buffer():
        termios.tcflush(sys.stdin.fileno(), termios.TCIFLUSH)

    def _ler_tecla():
        fd = sys.stdin.fileno()
        antigo = termios.tcgetattr(fd)
        try:
            tty.setcbreak(fd)  # cbreak mantém o Ctrl+C funcionando
            return sys.stdin.read(1)
        finally:
            termios.tcsetattr(fd, termios.TCSADRAIN, antigo)


AUTO = False


def esperar(opcoes):
    """Espera uma tecla entre as opções ({tecla: rótulo}). Espaço e Enter valem como ' '."""
    if AUTO:
        return " "
    dica = " · ".join(f"[{'espaço' if k == ' ' else k}] {v}" for k, v in opcoes.items())
    print(cinza("  " + dica), end="", flush=True)
    if not sys.stdin.isatty():
        resp = input().strip().lower()[:1] or " "
        return resp if resp in opcoes else " "
    _limpar_buffer()  # evita que um espaço apertado durante o comando pule o próximo passo
    while True:
        try:
            ch = _ler_tecla().lower()
        except KeyboardInterrupt:
            ch = "q"
        if ch in ("\r", "\n"):
            ch = " "
        if ch in opcoes:
            print("\r\033[2K" if COR else "")
            return ch


def titulo(n, nome, fala):
    print()
    print(ciano("━" * 72))
    print(negrito(ciano(f" FASE {n} · {nome}")))
    if fala:
        print(cinza(f" {fala}"))
    print(ciano("━" * 72))


# ---------------------------------------------------------------- comandos

class Sair(Exception):
    pass


def _filtrar(linha):
    """Devolve a linha (talvez encurtada) se ela interessa para a plateia, ou None."""
    s = linha.rstrip()
    m = re.search(r"GlobalExceptionHandler\s+:\s+(.*)", s)
    if m:
        cor = vermelho if " ERROR " in s else amarelo
        return cor("    " + m.group(1))
    m = re.search(r"\b(FI\d \|.*)", s)
    if m:
        return negrito("  " + m.group(1))
    if re.match(r"\s*(Funcionalidade|Cenário|Esquema do Cenário)", s):
        return negrito(re.sub(r"\s+# .*$", "", s))
    if re.match(r"\s*✔", s):
        return verde(re.sub(r"\s+# .*$", "", s))
    if re.match(r"\s*(✘|↷)", s):
        return vermelho(re.sub(r"\s+# .*$", "", s))
    if "Tests run:" in s:
        ok = "Failures: 0, Errors: 0" in s
        return (verde if ok else vermelho)(s)
    if "BUILD SUCCESS" in s:
        return verde(s)
    if "BUILD FAILURE" in s or s.startswith("[ERROR]"):
        return vermelho(s)
    if "[INFO] Running" in s or "MASSA PRONTA" in s:
        return negrito(s)
    return None


def pasta_logs():
    global LOGS
    try:
        LOGS.mkdir(parents=True, exist_ok=True)
        (LOGS / ".teste").touch()
    except OSError:  # target/ criado como root pelo container de testes
        LOGS = Path(tempfile.gettempdir()) / "agendafacil-apresentacao"
        LOGS.mkdir(parents=True, exist_ok=True)
    return LOGS


def rodar(cmd, env_extra=None, filtrar=True, nome_log=None, completo=False):
    """Roda um comando mostrando a saída (filtrada ou inteira). Devolve True se saiu com 0."""
    print(cinza("  $ ") + " ".join(cmd))
    env = dict(os.environ, **(env_extra or {}))
    log = open(pasta_logs() / (nome_log or "ultimo-comando.log"), "w", encoding="utf-8")
    inicio = time.time()
    status_aberto = False
    try:
        proc = subprocess.Popen(
            cmd, cwd=RAIZ, env=env, stdin=subprocess.DEVNULL,
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
            text=True, encoding="utf-8", errors="replace", bufsize=1,
        )
    except FileNotFoundError:
        print(vermelho(f"  comando não encontrado: {cmd[0]}"))
        return False
    try:
        for linha in proc.stdout:
            linha = linha.replace("\r", "")
            log.write(linha)
            mostrar = linha.rstrip() if (completo or not filtrar) else _filtrar(linha)
            if mostrar is not None:
                if status_aberto:
                    print("\r\033[2K", end="")
                    status_aberto = False
                print(mostrar, flush=True)
            elif COR and linha.strip():
                seg = int(time.time() - inicio)
                largura = max(10, shutil.get_terminal_size().columns - 16)
                resumo = linha.strip()[:largura]
                print(f"\r\033[2K{cinza(f'  ⏳ {seg:>3}s  {resumo}')}", end="", flush=True)
                status_aberto = True
        proc.wait()
    except KeyboardInterrupt:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
        if status_aberto:
            print("\r\033[2K", end="")
        print(amarelo("  interrompido (Ctrl+C)"))
        return False
    finally:
        log.close()
    if status_aberto:
        print("\r\033[2K", end="")
    seg = time.time() - inicio
    if proc.returncode == 0:
        print(verde(f"  ✓ ok em {seg:.0f}s"))
        return True
    print(vermelho(f"  ✗ saiu com código {proc.returncode} em {seg:.0f}s (log: {log.name})"))
    return False


def http(metodo, caminho, corpo=None):
    """Faz a requisição e devolve (status, cabeçalhos, corpo json/texto)."""
    dados = json.dumps(corpo).encode() if corpo is not None else None
    req = urllib.request.Request(BASE + caminho, data=dados, method=metodo)
    if dados:
        req.add_header("Content-Type", "application/json")
    try:
        with urllib.request.urlopen(req, timeout=15) as r:
            status, cab, txt = r.status, r.headers, r.read().decode("utf-8")
    except urllib.error.HTTPError as e:
        status, cab, txt = e.code, e.headers, e.read().decode("utf-8")
    try:
        return status, cab, json.loads(txt, parse_float=decimal.Decimal) if txt else None
    except ValueError:
        return status, cab, txt


def _imprimir_corpo(corpo):
    if isinstance(corpo, dict) and isinstance(corpo.get("slots"), list):
        horas = [s["startAt"][11:16] for s in corpo["slots"]]
        print(f"    serviço {corpo.get('serviceId')} em {corpo.get('date')} "
              f"({corpo.get('durationMinutes')} min): {len(horas)} horários livres")
        print("    " + negrito(" ".join(horas) or "(nenhum)"))
        return
    txt = corpo if isinstance(corpo, str) else _json_bonito(corpo)
    for l in txt.splitlines():
        print("    " + l)


def _json_bonito(corpo):
    """JSON indentado que preserva os decimais originais (50.00 continua 50.00)."""
    txt = json.dumps(corpo, ensure_ascii=False, indent=2, default=lambda d: f"@@{d}@@")
    return re.sub(r'"@@(.*?)@@"', r"\1", txt)


def chamar(metodo, caminho, corpo=None, esperado=None):
    """Mostra a requisição e a resposta. Devolve (ok, corpo, cabeçalhos)."""
    print(negrito(f"  → {metodo} {caminho}"))
    if corpo is not None:
        print(cinza("    " + json.dumps(corpo, ensure_ascii=False)))
    try:
        status, cab, resp = http(metodo, caminho, corpo)
    except Exception as e:  # conexão recusada etc.
        print(vermelho(f"  ✗ sem resposta: {e}"))
        return False, None, None
    ok = esperado is None or status == esperado
    cor = verde if ok else vermelho
    extra = f"  (esperado {esperado})" if not ok else ""
    print(cor(f"  ← {status}{extra}"))
    if cab and cab.get("Location"):
        print(f"    Location: {cab.get('Location')}")
    _imprimir_corpo(resp)
    return ok, resp, cab


def esperar_api(timeout=240):
    print(cinza(f"  aguardando {BASE}/services responder..."), end="", flush=True)
    fim = time.time() + timeout
    while time.time() < fim:
        try:
            if http("GET", "/services")[0] == 200:
                print(verde(" no ar"))
                return True
        except Exception:
            pass
        time.sleep(2)
        print(cinza("."), end="", flush=True)
    print(vermelho(" não respondeu a tempo"))
    return False


def esperar_massa(timeout=420):
    print(cinza("  aguardando \"MASSA PRONTA\" no log da aplicação..."), end="", flush=True)
    fim = time.time() + timeout
    while time.time() < fim:
        r = subprocess.run(CARGA + ["logs", "app"], cwd=RAIZ, capture_output=True, text=True,
                           encoding="utf-8", errors="replace", env=dict(os.environ, **CARGA_ENV))
        m = re.search(r"MASSA PRONTA.*", r.stdout)
        if m:
            print()
            print(verde("  " + m.group(0)))
            return True
        time.sleep(3)
        print(cinza("."), end="", flush=True)
    print(vermelho(" não apareceu a tempo"))
    return False


def abrir(url):
    print(cinza(f"  abrindo {url}"))
    webbrowser.open(url)


# ---------------------------------------------------------------- roteiro
# Cada fase é uma lista de passos (rótulo, função). A função devolve True/False.

CTX = {}  # estado compartilhado entre passos (ids criados)


def mvn_teste(classe, log):
    return lambda: rodar(["docker", "compose", "run", "--rm", "-T", "test", "test", f"-Dtest={classe}"],
                         nome_log=log, completo=ARGS.completo)


def criar(hora, esperado, sem_contato=False, guardar=None):
    def f():
        corpo = {"clientName": "Ana Souza", "clientContact": "ana@email.com",
                 "serviceId": 1, "startAt": f"{DATA}T{hora}"}
        if sem_contato:
            del corpo["clientContact"]
        ok, resp, _ = chamar("POST", "/appointments", corpo, esperado)
        if ok and guardar and isinstance(resp, dict):
            CTX[guardar] = resp.get("id")
        return ok
    return f


def cancelar(chave, esperado):
    def f():
        if CTX.get(chave) is None:
            print(vermelho("  o agendamento das 11:00 não foi criado nesta execução"))
            return False
        return chamar("PATCH", f"/appointments/{CTX[chave]}/cancel", esperado=esperado)[0]
    return f


def zerar_banco():
    """down + remove só o volume do banco; 'down -v' apagaria também o cache do Maven."""
    rodar(CARGA + ["down"], env_extra=CARGA_ENV, filtrar=False)  # libera a 8080 se sobrou a carga
    if not rodar(["docker", "compose", "down"], filtrar=False):
        return False
    subprocess.run(["docker", "volume", "rm", "agendafacil_agendafacil-data"],
                   capture_output=True)  # ok se não existir
    print(verde("  banco zerado"))
    return True


def persistencia():
    if not rodar(["docker", "compose", "down"], filtrar=False):
        return False
    if not rodar(["docker", "compose", "up", "-d", "app"], filtrar=False):
        return False
    if not esperar_api():
        return False
    ok, resp, _ = chamar("GET", "/appointments", esperado=200)
    if ok and isinstance(resp, list):
        print(verde(f"  {len(resp)} agendamento(s) continuam no banco depois do down + up"))
    return ok


def k6(vus, nome, duracao=None):
    def f():
        cmd = CARGA + ["run", "--rm", "-T", "k6", "run", "-e", f"VUS={vus}", "-e", f"NOME={nome}"]
        if duracao:
            cmd += ["-e", f"DURACAO={duracao}"]
        return rodar(cmd + ["carga.js"], env_extra=CARGA_ENV, nome_log=f"k6-{nome}.log",
                     completo=True) if ARGS.completo else _k6_filtrado(cmd + ["carga.js"], nome)
    return f


def _k6_filtrado(cmd, nome):
    # mostra o resumo do k6 inteiro, mas esconde as linhas de progresso ("running (...)")
    global _filtrar
    original = _filtrar
    _filtrar = lambda l: None if re.search(r"running \(|default\s+\[|^\s*$", l) else l.rstrip()
    try:
        return rodar(cmd, env_extra=CARGA_ENV, nome_log=f"k6-{nome}.log")
    finally:
        _filtrar = original


def fases():
    return [
        ("Subida da aplicação", "Banco zerado e aplicação no ar via Docker Compose (H2 em arquivo no volume).", [
            ("zerar o banco (preserva o cache do Maven)", zerar_banco),
            ("subir: docker compose up -d --build app",
             lambda: rodar(["docker", "compose", "up", "-d", "--build", "app"], completo=ARGS.completo)),
            ("esperar a API e abrir o Swagger", lambda: esperar_api() and (abrir(BASE + "/swagger-ui.html") or True)),
        ]),
        ("Agendar e cancelar", "RF02 e RF04 com RN01, RN04, RN05 e RN07, pela API real.", [
            ("POST Ana às 10:00 → 201 CONFIRMED com Location (RF02, RN07)", criar("10:00", 201, guardar="id10")),
            ("POST às 10:30 → 409 TIME_CONFLICT (RN04)", criar("10:30", 409)),
            ("POST às 11:00 → 201, encostar não é conflito (decisão 3)", criar("11:00", 201, guardar="id11")),
            ("POST sem clientContact → 400 VALIDATION_ERROR (RN01)", criar("14:00", 400, sem_contato=True)),
            ("PATCH cancel no das 11:00 → 200 CANCELLED (RF04)", cancelar("id11", 200)),
            ("PATCH cancel de novo → 409 ALREADY_CANCELLED (RN05)", cancelar("id11", 409)),
        ]),
        ("Consultas", "RF01, RF03 e RF05 sobre os dados que acabamos de criar.", [
            ("GET /services → nome, descrição, preço e duração (RF01)",
             lambda: chamar("GET", "/services", esperado=200)[0]),
            ("GET /appointments → um CONFIRMED e um CANCELLED (RF03)",
             lambda: chamar("GET", "/appointments", esperado=200)[0]),
            ("GET /appointments/{id} do das 10:00 (RF03)",
             lambda: chamar("GET", f"/appointments/{CTX.get('id10', 1)}", esperado=200)[0]),
            (f"GET disponibilidade em {DATA}: 10:00 some, 09:00 e 11:00 aparecem (RF05, RN06)",
             lambda: chamar("GET", f"/appointments/availability?serviceId=1&date={DATA}", esperado=200)[0]),
            ("GET disponibilidade em 2020-01-01 → 400 PAST_DATE",
             lambda: chamar("GET", "/appointments/availability?serviceId=1&date=2020-01-01", esperado=400)[0]),
        ]),
        ("Persistência", "Os dados sobrevivem a docker compose down + up (sem -v).", [
            ("down + up e conferir os agendamentos", persistencia),
        ]),
        ("Concorrência", "10 requisições simultâneas: 1 aceita e 9 rejeitadas, 5 rodadas (lock único, decisão 7).", [
            ("ConcorrenciaTest", mvn_teste("ConcorrenciaTest", "concorrencia.log")),
        ]),
        ("BDD", "Dado → Quando → Então ligado a métodos Java pelo Cucumber, rodando contra a API real.", [
            ("RunCucumberTest (esperado: Tests run: 17, Failures: 0)", mvn_teste("RunCucumberTest", "bdd.log")),
            ("abrir o relatório HTML do Cucumber",
             lambda: (abrir((RAIZ / "target" / "cucumber-report.html").as_uri()) or True)),
        ]),
        ("Fault Injection", "Quebrar de propósito e conferir resposta E consistência do banco (FI1 a FI5).", [
            ("InjecaoDeFalhasTest (FI4 espera ~10 s; esperado: Tests run: 6, Failures: 0)",
             mvn_teste("InjecaoDeFalhasTest", "fault-injection.log")),
        ]),
        ("Desempenho", "Teste de carga no GET /appointments/availability com 567 agendamentos (k6).", [
            ("liberar a porta 8080: docker compose down", lambda: rodar(["docker", "compose", "down"], filtrar=False)),
            ("subir no perfil carga", lambda: rodar(CARGA + ["up", "-d", "--build", "app"],
                                                    env_extra=CARGA_ENV, completo=ARGS.completo)),
            ("esperar a massa de 567 registros", esperar_massa),
            ("aquecimento de 30 s, sem medir (pode pular com [p])", k6(10, "aquecimento-apresentacao", "30s")),
            ("experimento A ao vivo: 10 VUs por 1 min", k6(10, "video-apresentacao-A")),
        ]),
        ("Encerramento", "Derruba os containers da carga e o banco dela.", [
            ("docker compose -p agendafacil-carga down -v",
             lambda: rodar(CARGA + ["down", "-v"], env_extra=CARGA_ENV, filtrar=False)),
        ]),
    ]


def preparar():
    """Fora da apresentação: deixa imagens, build e dependências Maven prontos."""
    titulo("—", "Preparação", "Baixa imagens e dependências para não esperar ao vivo.")
    passos = [
        ["docker", "compose", "build", "app"],
        ["docker", "compose", "--profile", "tools", "pull", "test", "k6"],
        ["docker", "compose", "run", "--rm", "-T", "test", "test", "-Dtest=PeriodoTest"],
    ]
    ok = all(rodar(p, completo=ARGS.completo) for p in passos)
    print(verde("\n  pronto para apresentar.") if ok else vermelho("\n  algo falhou; veja acima."))
    return 0 if ok else 1


def executar_passo(rotulo, fn):
    """Pausa, executa e trata falha. Devolve False se o usuário pediu para sair."""
    print()
    print(negrito(f"▶ {rotulo}"))
    tecla = esperar({" ": "executar", "p": "pular", "q": "sair"})
    if tecla == "q":
        raise Sair
    if tecla == "p":
        print(cinza("  (pulado)"))
        return
    while True:
        try:
            ok = fn()
        except KeyboardInterrupt:
            print(amarelo("  interrompido (Ctrl+C)"))
            ok = False
        if ok:
            return
        tecla = esperar({"r": "repetir", " ": "seguir mesmo assim", "q": "sair"})
        if tecla == "q":
            raise Sair
        if tecla == " ":
            return


def principal():
    global AUTO, ARGS
    p = argparse.ArgumentParser(description="Smoke da apresentação ao vivo do AgendaFácil.")
    p.add_argument("--fase", type=int, default=1, help="começa nesta fase (1 = primeira)")
    p.add_argument("--listar", action="store_true", help="lista as fases e sai")
    p.add_argument("--preparar", action="store_true", help="build, imagens e dependências (rodar antes)")
    p.add_argument("--auto", action="store_true", help="não pausa entre os passos")
    p.add_argument("--completo", action="store_true", help="mostra a saída inteira dos comandos")
    ARGS = p.parse_args()
    AUTO = ARGS.auto
    lista = fases()

    if ARGS.listar:
        for i, (nome, fala, passos) in enumerate(lista, 1):
            print(f"{i}. {nome} ({len(passos)} passo(s)) — {fala}")
        return 0

    if subprocess.run(["docker", "compose", "version"], capture_output=True).returncode != 0:
        print(vermelho("Docker Compose não encontrado. Abra o Docker e tente de novo."))
        return 1

    if ARGS.preparar:
        return preparar()

    print(negrito("AgendaFácil · execução ao vivo"))
    print(cinza(f"projeto: {RAIZ}"))
    print(cinza(f"logs completos de cada comando: {LOGS}"))
    for i, (nome, _, _) in enumerate(lista, 1):
        marca = cinza("  (pulada)") if i < ARGS.fase else ""
        print(f"  {i}. {nome}{marca}")

    try:
        for i, (nome, fala, passos) in enumerate(lista, 1):
            if i < ARGS.fase:
                continue
            titulo(i, nome, fala)
            for rotulo, fn in passos:
                executar_passo(rotulo, fn)
        print()
        print(verde(negrito("✓ roteiro concluído")))
    except Sair:
        print()
        print(amarelo("saindo. Para limpar depois: docker compose down -v  e  "
                      "docker compose -p agendafacil-carga down -v"))
    return 0


ARGS = None

if __name__ == "__main__":
    sys.exit(principal())
