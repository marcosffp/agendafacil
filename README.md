<img width="1600" style="height:auto; border-radius: 12px;" alt="banner" src="image/banner.png" />

# 📅 AgendaFácil: API REST de Agendamento de Serviços

> API REST de agendamento para um pequeno negócio com agenda única, desenvolvida para o Trabalho Final de Teste de Software e validada com BDD, Fault Injection e Teste de Desempenho.

**Curso:** Engenharia de Software
**Disciplina:** Teste de Software
**Trabalho:** Trabalho Final: BDD, Fault Injection e Teste de Desempenho ([enunciado](Trabalho_Final_Teste_de_Software.pdf))
**Versão final:** [`v1.3.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.3.1)

![Java](https://img.shields.io/badge/Java-21-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.1.3-6DB33F?style=for-the-badge&logo=springboot&logoColor=white)
![H2](https://img.shields.io/badge/Banco-H2-1021FF?style=for-the-badge&logo=databricks&logoColor=white)
![Cucumber](https://img.shields.io/badge/BDD-Cucumber_8.1.0-23D96C?style=for-the-badge&logo=cucumber&logoColor=white)
![JUnit](https://img.shields.io/badge/JUnit-6-25A162?style=for-the-badge&logo=junit5&logoColor=white)
![k6](https://img.shields.io/badge/Desempenho-k6_2.3.0-7D64FF?style=for-the-badge&logo=k6&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?style=for-the-badge&logo=docker&logoColor=white)
![Swagger](https://img.shields.io/badge/OpenAPI-Swagger_UI-85EA2D?style=for-the-badge&logo=swagger&logoColor=black)

![Resumo do relatório do Cucumber: 17 de 17 execuções aprovadas (11 cenários, que viram 17 execuções contando os exemplos)](evidencias/bdd/prints/00-resumo-cucumber.png)

---

## Sumário

- [Visão geral](#-visão-geral)
- [Versões](#-versões)
- [Funcionalidades e regras de negócio](#-funcionalidades-e-regras-de-negócio)
- [Tecnologias e versões](#-tecnologias-e-versões)
- [Organização do código](#-organização-do-código)
- [Pré-requisitos](#-pré-requisitos)
- [Como rodar com Docker](#-como-rodar-com-docker)
- [Demonstração guiada](#-demonstração-guiada-apresentação-ao-vivo)
- [Teste de desempenho](#-teste-de-desempenho-m7)
- [Como rodar sem Docker](#-como-rodar-sem-docker)
- [Testes](#-testes)
- [Limitações conhecidas](#-limitações-conhecidas)
- [Documentação](#-documentação)
- [Entregáveis do enunciado](#-entregáveis-do-enunciado)
- [Evidências](#-evidências)
- [Vídeo](#-vídeo)
- [Integrantes](#-integrantes)

---

## 🎯 Visão geral

O AgendaFácil atende um pequeno negócio com **uma agenda única** (um atendimento por vez, das 08:00 às 18:00): o cliente consulta os serviços oferecidos e os horários livres, agenda um horário e pode cancelá-lo. Não há interface gráfica; a API é usada pelo Swagger, por `curl` ou pelos testes. Os dados ficam num banco **H2 em arquivo** (no Docker, dentro do volume `agendafacil-data`), então sobrevivem a reinícios.

O trabalho tem três desafios, e cada um tem documentação e evidências próprias:

| Desafio | O que foi feito | Detalhes |
| --- | --- | --- |
| **BDD** | 11 cenários Cucumber em português (17 execuções contando os exemplos), com contraprovas | [docs/bdd.md](docs/bdd.md) |
| **Fault Injection** | 5 cenários e 1 variante, com falhas simuladas por dublês do Mockito (`@MockitoSpyBean`) e contraprovas | [docs/fault-injection.md](docs/fault-injection.md) |
| **Desempenho** | Testes de carga com k6 sobre a consulta de disponibilidade: 3 rodadas de 10 VUs e 3 de 30 VUs | [docs/desempenho.md](docs/desempenho.md) |

> 📌 **Estado atual:** implementação, testes, experimentos de desempenho e documentação concluídos. **Versão final: tag `v1.3.1`.** Vídeo demonstrativo publicado (seção [Vídeo](#-vídeo)).

---

## 🏷️ Versões

| Tag | Commit | Testes | Mudança |
| --- | --- | --- | --- |
| [`v1.0`](https://github.com/marcosffp/agendafacil/releases/tag/v1.0) | `cd900cd` | 173 | Versão medida no teste de desempenho |
| [`v1.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.1) | `eb1706e` | 174 | Ajustes em testes e documentação |
| [`v1.2`](https://github.com/marcosffp/agendafacil/releases/tag/v1.2) | `878f415` | 176 | Mais cenários BDD (RN01 e RN05) e logs das contraprovas |
| [`v1.2.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.2.1) | `7523561` | 186 | Corrige entradas inválidas no `POST /appointments` (ex.: data `2027-02-29`). Versão do vídeo |
| [`v1.3`](https://github.com/marcosffp/agendafacil/releases/tag/v1.3) | `19bd049` | 186 | Adiciona a [apresentação](docs/apresentacao/AgendaFacil-Apresentacao.pdf) |
| [`v1.3.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.3.1) | `ffcf6bb` | 186 | **Versão final**: script de demonstração guiada ([`scripts/apresentacao.py`](scripts/apresentacao.py)) |

> 🔎 **Nota:** a aplicação só mudou na `v1.2.1`, e isso não afeta o endpoint medido ([docs/desempenho.md](docs/desempenho.md#versão-medida)).

---

## ⚙️ Funcionalidades e regras de negócio

Foram implementados os 5 requisitos funcionais do enunciado (RF01 a RF05) e as 7 regras de negócio sugeridas (RN01 a RN07), com 8 decisões da equipe que as completam. Detalhes em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md); rotas, campos e erros em [docs/contrato.md](docs/contrato.md).

### Rotas

| Rota | RF | O que faz |
| --- | --- | --- |
| `GET /services` | RF01 | Lista os serviços: nome, descrição, preço e duração |
| `POST /appointments` | RF02 | Cria um agendamento (nome e contato do cliente, serviço e início), já confirmado |
| `GET /appointments` | RF03 | Lista todos os agendamentos, inclusive os cancelados |
| `GET /appointments/{id}` | RF03 | Consulta um agendamento |
| `PATCH /appointments/{id}/cancel` | RF04 | Cancela um agendamento ativo e libera o horário |
| `GET /appointments/availability?serviceId=&date=` | RF05 | Horários livres de um serviço numa data, sem conflito com agendamentos ativos |

### Regras de negócio

| Regra | Resumo |
| --- | --- |
| RN01 | Nome e contato do cliente são obrigatórios |
| RN02 | Só serviços cadastrados podem ser agendados |
| RN03 | Não se agenda no passado |
| RN04 | Dois agendamentos ativos não podem se sobrepor (considerando a duração; encostar não é conflito) |
| RN05 | Só se cancela agendamento existente e ainda não cancelado |
| RN06 | O cancelamento libera o horário |
| RN07 | O agendamento só é confirmado depois de todas as validações, numa única transação |

### Exemplos

Com a aplicação rodando:

```bash
curl -s localhost:8080/services
curl -s localhost:8080/appointments
curl -s "localhost:8080/appointments/availability?serviceId=1&date=2027-03-10"

# criar (201 + cabeçalho Location) e cancelar (200)
curl -si -X POST localhost:8080/appointments -H 'Content-Type: application/json' \
  -d '{"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00"}'
curl -s -X PATCH localhost:8080/appointments/1/cancel
```

> 🪟 **Windows (PowerShell):** use `curl.exe` e aspas duplas escapadas no `-d`, ou faça as requisições pelo Swagger.

> 🔒 **Concorrência:** duas requisições simultâneas para o mesmo horário nunca são aceitas juntas, porque a criação passa por um lock único (decisão 7 em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md)).

---

## 🧰 Tecnologias e versões

| Item | Versão |
| --- | --- |
| Java | 21 (imagem `eclipse-temurin:21.0.13_9`) |
| Spring Boot | 4.1.3 (Spring Framework 7) |
| Banco | H2 (arquivo na aplicação, memória nos testes) |
| Testes | JUnit 6, AssertJ, Mockito, `RestTestClient` |
| BDD | Cucumber 8.1.0 (cenários em português) |
| Documentação da API | springdoc-openapi 3.1.1 (Swagger UI) |
| Desempenho | k6 2.3.0 (imagem `grafana/k6:2.3.0`) |
| Build | Maven 3.9.16 via Maven Wrapper |
| Containers | Docker + Docker Compose |

---

## 🗂️ Organização do código

| Pasta | Conteúdo |
| --- | --- |
| `src/main/java/com/agendafacil/web` | Controllers REST e formatos de entrada e saída (DTOs) |
| `src/main/java/com/agendafacil/agenda` | Regras de negócio: criação, cancelamento, consultas, disponibilidade, conflito e proteção contra concorrência |
| `src/main/java/com/agendafacil/domain`, `repository` | Entidades JPA (`Service`, `Appointment`) e acesso ao banco |
| `src/main/java/com/agendafacil/error` | Códigos de erro e tratador global (formato `{code, message}`) |
| `src/main/java/com/agendafacil/config`, `carga` | Relógio (`Clock`), carga inicial dos serviços e gerador da massa de desempenho (perfil `carga`) |
| `src/test` | Testes unitários, de integração, de concorrência, BDD (`features/` e `bdd/`) e de Fault Injection (`falhas/`) |
| `desempenho/` | Scripts k6 e resultados brutos das rodadas |
| `scripts/` | `apresentacao.py`: roda a demonstração inteira em fases, avançando por tecla |
| `docs/` | Documentação de cada desafio, contrato da API, regras e decisões |
| `evidencias/` | Prints e saídas registradas das execuções |
| `image/` | Banner do README e banner institucional do rodapé |

---

## 📋 Pré-requisitos

- **Opção recomendada:** Docker com Docker Compose v2. Nada mais precisa ser instalado.
- Opção sem Docker: JDK 21 (o Maven é baixado pelo wrapper) e k6.

---

## 🐳 Como rodar com Docker

```bash
# Aplicação (porta 8080). A primeira vez baixa as dependências e demora alguns minutos.
docker compose up -d --build app
docker compose logs -f app          # acompanhar o log (Ctrl+C sai do log, a aplicação continua)

# Todos os testes (unitários, integração e BDD), num container JDK 21
docker compose run --rm test

# Só uma classe de teste
docker compose run --rm test test -Dtest=PeriodoTest

# Script k6 mínimo contra a aplicação (sobe a aplicação se precisar)
docker compose run --rm k6 run smoke.js

# Parar (os dados ficam no volume agendafacil-data)
docker compose down

# Parar e APAGAR o banco
docker compose down -v

# Perfil "carga" (testes de desempenho): zera o banco e gera a massa a cada subida.
# Esperar a linha "MASSA PRONTA: 567 registros" no log antes de medir.
SPRING_PROFILES_ACTIVE=carga docker compose up -d --build app     # Linux / macOS (usa o volume do perfil padrão; para medir, ver a seção abaixo, com -p agendafacil-carga)
# PowerShell: $env:SPRING_PROFILES_ACTIVE="carga"; docker compose up -d --build app
# cmd: set SPRING_PROFILES_ACTIVE=carga e, na linha seguinte, docker compose up -d --build app
docker compose logs -f app
```

### Endereços com a aplicação rodando

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Serviços: http://localhost:8080/services
- Disponibilidade: http://localhost:8080/appointments/availability?serviceId=1&date=2027-03-10

### Observações por sistema operacional

> 🪟 **Windows:** os comandos `docker compose` funcionam iguais no PowerShell e no Prompt de Comando. As exceções são as variáveis de ambiente (`VAR=x comando` e `export`; no PowerShell, `$env:VAR="x"`, e no cmd, `set VAR=x`, sempre numa linha antes do comando) e o `grep` (no PowerShell, `Select-String`; no cmd, `findstr`). No Git Bash tudo funciona como está escrito.

> 🐧 **Linux nativo (k6):** o container do k6 roda como o usuário `k6` (uid 12345) e grava os resultados em `desempenho/resultados/`, que é uma pasta do host. Se a gravação falhar por permissão, liberar a pasta com `chmod o+w desempenho/resultados`. No Docker Desktop (Windows e macOS) isso não é necessário.

> 🐧 **Linux (testes):** o container de testes roda como root e escreve em `target/` na pasta do projeto. Se depois precisar apagar `target/` sem Docker, use `sudo rm -rf target` ou rode `docker compose run --rm --entrypoint rm test -rf target`.

---

## 🎬 Demonstração guiada (apresentação ao vivo)

O script [`scripts/apresentacao.py`](scripts/apresentacao.py) executa a demonstração inteira em fases (subida, agendar e cancelar, consultas, persistência, concorrência, BDD, Fault Injection e desempenho), parando antes de cada passo. Precisa só de Python 3.8+ e Docker; funciona em Linux, macOS e Windows.

```bash
python3 scripts/apresentacao.py --preparar   # uma vez antes: baixa imagens e dependências
python3 scripts/apresentacao.py              # demonstração (Windows: py scripts\apresentacao.py)
```

**Teclas:** espaço (ou Enter) executa o passo, `p` pula, `r` repete após uma falha e `q` sai.

**Opções:** `--fase N` (começa na fase N), `--listar`, `--auto` (sem pausas) e `--completo` (saída inteira dos comandos).

> ⚠️ **Atenção:** a fase 1 **apaga o banco** do perfil padrão, e a fase de desempenho precisa de internet (o `carga.js` importa o `textSummary` de `jslib.k6.io`). Os logs completos ficam em `target/apresentacao/`.

---

## 🚀 Teste de desempenho (M7)

**Endpoint medido:** `GET /appointments/availability?serviceId=1&date=2027-03-10`, com a massa do perfil `carga`. Script: [`desempenho/carga.js`](desempenho/carga.js).

São testes de **carga**:

- **Experimento A:** 10 VUs por 1 minuto.
- **Experimento B:** 30 VUs por 1 minuto.
- Cada VU faz uma pausa de 0,1 s entre as requisições.
- Foram 3 rodadas de cada, alternando A e B.

A partir da `v1.1`, o script declara como `thresholds` um SLO de referência didática (p95 < 2 s e erros < 1%); o enunciado não fixa meta de desempenho, e os `thresholds` não mudam a carga. Método, tipo de teste, SLO, resultados e análise em [docs/desempenho.md](docs/desempenho.md).

O projeto Compose `agendafacil-carga` (`-p`) isola a medição do volume de dados do perfil padrão.

> ⚠️ **Atenção:** a variável `SPRING_PROFILES_ACTIVE=carga` precisa estar definida também no `run` do k6, senão o Compose recria a aplicação no perfil padrão. Nesse caso o teste **não** aborta (o volume do projeto ainda tem os 567 registros), mas mede uma JVM recém-criada, sem aquecimento e fora do perfil `carga`: o resultado não é comparável.

```bash
# Linux / macOS (antes dos comandos, no PowerShell: $env:SPRING_PROFILES_ACTIVE="carga"; no cmd: set SPRING_PROFILES_ACTIVE=carga)
export SPRING_PROFILES_ACTIVE=carga

# Cada rodada: reiniciar a aplicação (zera o banco e gera a massa de novo) e esperar "MASSA PRONTA"
docker compose -p agendafacil-carga rm -sf app
docker compose -p agendafacil-carga up -d --build app
docker compose -p agendafacil-carga logs app | grep "MASSA PRONTA"   # PowerShell: | Select-String "MASSA PRONTA"; cmd: | findstr "MASSA PRONTA"

# Aquecimento descartado (JIT do Java)
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e DURACAO=30s -e NOME=aquecimento-1 carga.js

# Experimento (VUS=10 no A, VUS=30 no B). Use nomes começados por "teste-" (ignorados pelo Git):
# A-rodadaN e B-rodadaN são os nomes das rodadas oficiais, e reutilizá-los sobrescreve os arquivos versionados.
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e NOME=teste-A carga.js

# Ao final
docker compose -p agendafacil-carga down -v
```

Sem Docker: subir com o perfil `carga` (seção [Como rodar sem Docker](#-como-rodar-sem-docker)) e rodar `cd desempenho && k6 run -e VUS=10 -e NOME=teste-A carga.js`. Cada execução grava `desempenho/resultados/<NOME>.json` (tudo) e `<NOME>-resumo.json` (tempo médio, p95, RPS e taxa de erros). O script baixa o `textSummary` de `jslib.k6.io`; sem internet, remover esse `import` e a linha `stdout` do `handleSummary`.

> 🪟 **Windows (PowerShell):** o perfil `carga` é definido antes do comando: `$env:SPRING_PROFILES_ACTIVE="carga"; docker compose up -d --build app`. Depois de medir, `docker compose down` e subir de novo sem a variável volta ao perfil padrão (mas o banco ficou com a massa; `docker compose down -v` apaga).

---

## 💻 Como rodar sem Docker

```bash
# Linux / macOS
./mvnw spring-boot:run      # aplicação
./mvnw test                 # testes

# Windows
mvnw.cmd spring-boot:run
mvnw.cmd test

# Perfil "carga" (massa dos testes de desempenho)
./mvnw spring-boot:run -Dspring-boot.run.profiles=carga       # Linux / macOS
mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=carga     # Windows

# k6
cd desempenho && k6 run smoke.js
cd desempenho && k6 run -e VUS=10 -e NOME=teste-A carga.js     # M7, com o perfil carga no ar
```

Sem Docker, o banco fica em `./data/agendafacil.mv.db`. Apagar a pasta `data/` zera o banco.

---

## 🧪 Testes

| Tipo | Onde | Comando |
| --- | --- | --- |
| Unitários (conflito, horário, grade de horários, relógio) | `src/test/java/com/agendafacil/agenda`, `config` | `docker compose run --rm test test -Dtest="PeriodoTest,HorarioDeFuncionamentoTest,GradeDeHorariosTest,ClockConfigTest"` |
| Integração (tratador de erros) | `src/test/java/com/agendafacil/error` | `docker compose run --rm test test -Dtest=GlobalExceptionHandlerTest` |
| Integração (consultas RF01, RF03, RF05 e erros de entrada) | `src/test/java/com/agendafacil/web` | `docker compose run --rm test test -Dtest="ServiceControllerTest,AppointmentQueryTest,AvailabilityTest,ConsultasErrosDeEntradaTest"` |
| Integração (criação RF02 e cancelamento RF04) | `src/test/java/com/agendafacil/web` | `docker compose run --rm test test -Dtest="AppointmentCreationTest,AppointmentCancelTest"` |
| Concorrência (10 threads, 5 rodadas por cenário) | `src/test/java/com/agendafacil/web/ConcorrenciaTest.java` | `docker compose run --rm test test -Dtest=ConcorrenciaTest` |
| BDD (Cucumber, 11 cenários: 10 de criação e cancelamento, C1 a C10, e 1 de consulta de serviços, RF01) | `src/test/resources/features`, `src/test/java/com/agendafacil/bdd` | `docker compose run --rm test test -Dtest=RunCucumberTest` |
| Fault Injection (5 cenários e 1 variante, Mockito `@MockitoSpyBean`) | `src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java` | `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest` |
| Gerador da massa de desempenho (perfil `carga`) | `src/test/java/com/agendafacil/carga/GeradorDeMassaTest.java` | `docker compose run --rm test test -Dtest=GeradorDeMassaTest` |

**Total: 186 testes** (`docker compose run --rm test`), dos quais 17 são execuções do Cucumber (11 cenários: C1 a C10 e o de RF01; 17 execuções contando os exemplos) e 6 são de Fault Injection.

Relatório do Cucumber: `target/cucumber-report.html`, gerado a cada execução.

Os testes de integração sobem a aplicação em porta aleatória, usam H2 em memória com nome único por contexto, relógio parado em `2027-03-01T09:00` (fuso America/Sao_Paulo) e limpam o banco antes de cada teste. O relógio é o `RelogioDeTeste` (`src/test/java/com/agendafacil/support/`): um teste pode avançá-lo (o C7 do BDD faz isso) e ele volta às 09:00 antes de cada teste e de cada cenário. A classe base é `src/test/java/com/agendafacil/support/IntegrationTestBase.java`.

---

## ⚠️ Limitações conhecidas

- **Uma instância.** A proteção contra agendamentos simultâneos no mesmo horário é um lock em memória: vale para uma única instância da aplicação ([decisão 7](docs/regras-e-decisoes.md)).
- **H2.** Adequado ao trabalho; um ambiente real pediria um banco como PostgreSQL.
- **Fault Injection de nível micro.** As falhas são simuladas com dublês do Mockito dentro da aplicação; não há queda real do banco ([limitações](docs/fault-injection.md#limitações)).
- **Desempenho.** Os experimentos são testes de carga com pausa entre requisições: não medem a capacidade máxima, e o k6 rodou na mesma máquina da aplicação ([limitações](docs/desempenho.md#limitações)).
- **Datas.** A massa do perfil `carga` começa em 2027-03-01 e o perfil se recusa a subir a partir dessa data, porque não se agenda no passado (RN03); depois dela, é preciso avançar a data da massa e a consultada pelo script ([docs/desempenho.md](docs/desempenho.md#massa-de-dados)). Os testes automatizados não dependem da data, porque usam um relógio fixo.
- **Sem autenticação e sem interface gráfica** (o enunciado não os exige).

---

## 📚 Documentação

- [docs/apresentacao/](docs/apresentacao/AgendaFacil-Apresentacao.pdf): apresentação do trabalho (PDF)
- [docs/contrato.md](docs/contrato.md): rotas, campos, formato de datas, códigos de erro e mapeamento das exceções
- [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md): RN01 a RN07 e decisões da equipe
- [docs/bdd.md](docs/bdd.md): os 10 cenários BDD de criação e cancelamento (C1 a C10; com o de RF01, são 11), a regra que cada um cobre e como os steps funcionam
- [docs/fault-injection.md](docs/fault-injection.md): os 5 cenários de injeção de falhas, com a ficha de 6 itens de cada um, limitações e melhorias
- [docs/desempenho.md](docs/desempenho.md): versão medida (`v1.0`), massa de dados, método, tipo de teste (carga), SLO de referência, resultados das 6 rodadas, análise, limitações e melhorias

---

## 📦 Entregáveis do enunciado

| Entregável (enunciado) | Onde está |
| --- | --- |
| Código-fonte da aplicação (API REST com persistência) | [`src/main`](src/main), [docs/contrato.md](docs/contrato.md) |
| Documentação das funcionalidades escolhidas | [Funcionalidades](#-funcionalidades-e-regras-de-negócio), [docs/contrato.md](docs/contrato.md) |
| Regras de negócio consideradas | [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md) |
| BDD: descrição dos cenários, código e evidências | [docs/bdd.md](docs/bdd.md), [`src/test/resources/features`](src/test/resources/features), [`src/test/java/com/agendafacil/bdd`](src/test/java/com/agendafacil/bdd), [evidencias/bdd/](evidencias/bdd/) |
| Fault Injection: pontos de injeção, código, evidências das falhas e análise com melhorias | [docs/fault-injection.md](docs/fault-injection.md), [`InjecaoDeFalhasTest.java`](src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java), [evidencias/falhas/](evidencias/falhas/) |
| Desempenho: scripts, evidências, métricas, comparação e melhorias | [`desempenho/carga.js`](desempenho/carga.js), [desempenho/resultados/](desempenho/resultados/), [docs/desempenho.md](docs/desempenho.md), [evidencias/desempenho/](evidencias/desempenho/) |
| Evidências de execução dos testes | [Evidências](#-evidências) (prints e saídas registradas) |
| Instruções de instalação, configuração e execução | este README |
| Vídeo demonstrativo | [Vídeo](#-vídeo) |

---

## 🧾 Evidências

Cada pasta tem um README com a lista de prints e as saídas em texto de onde eles vieram. Os prints do Swagger e o do relatório do Cucumber são capturas de tela. Os demais **não são capturas de tela**: mostram, numa janela no estilo de terminal, a saída real registrada de cada execução, que está versionada ao lado do print (o cabeçalho de cada print diz o arquivo de origem; geradores em [`evidencias/gerar-prints.mjs`](evidencias/gerar-prints.mjs) e nos `gerar-prints.mjs` das pastas). As contraprovas do BDD e do Fault Injection têm um log por execução, com o `diff` da alteração temporária, em `evidencias/bdd/contraprovas/` e `evidencias/falhas/contraprovas/`.

| Evidência | Prints | Saídas em texto |
| --- | --- | --- |
| Fundação: persistência entre reinícios, k6 mínimo, testes num clone limpo | [evidencias/fundacao/prints/](evidencias/fundacao/prints/) | [evidencias/fundacao/](evidencias/fundacao/) |
| Consultas (RF01, RF03, RF05) na aplicação real | [evidencias/api/prints-m2/](evidencias/api/prints-m2/) (Swagger) | [m2-consultas.md](evidencias/api/m2-consultas.md), [m2-testes.log](evidencias/api/m2-testes.log) |
| Agendar e cancelar (RF02, RF04) e concorrência | [evidencias/api/prints-m3/](evidencias/api/prints-m3/) (Swagger e concorrência sem e com o lock) | [m3-agendar-cancelar.md](evidencias/api/m3-agendar-cancelar.md), [m3-concorrencia.md](evidencias/api/m3-concorrencia.md), [m3-testes.log](evidencias/api/m3-testes.log) |
| BDD: relatório do Cucumber, execução, suíte completa (186 testes) e 7 contraprovas | [evidencias/bdd/prints/](evidencias/bdd/prints/) | [evidencias/bdd/](evidencias/bdd/), [contraprovas/](evidencias/bdd/contraprovas/) |
| Fault Injection: execução e 5 contraprovas | [evidencias/falhas/prints/](evidencias/falhas/prints/) | [evidencias/falhas/](evidencias/falhas/), [contraprovas/](evidencias/falhas/contraprovas/) |
| Congelamento: clone limpo da `v1.0` | [evidencias/congelamento/prints/](evidencias/congelamento/prints/) | [evidencias/congelamento/](evidencias/congelamento/) |
| Desempenho: massa, 6 rodadas, comparativo, CPU/memória e validação dos `thresholds` | [evidencias/desempenho/prints/](evidencias/desempenho/prints/) | [evidencias/desempenho/](evidencias/desempenho/), [desempenho/resultados/](desempenho/resultados/) |

| Suíte completa (inclui o BDD) | Fault Injection | Desempenho |
| --- | --- | --- |
| ![Suíte completa: 186 testes](evidencias/bdd/prints/03-suite-completa.png) | ![Execução do Fault Injection](evidencias/falhas/prints/01-execucao-fault-injection.png) | ![Comparativo A × B](evidencias/desempenho/prints/07-comparativo-A-B.png) |

---

## 🎥 Vídeo

Vídeo demonstrativo (gravado a partir da tag `v1.2.1`): https://drive.google.com/file/d/17wzHggOZhghcjV3M8U0GqEWo027OSlkq/view?usp=sharing

---

## 👥 Integrantes

| Integrante | GitHub |
| --- | --- |
| Carlos Figueiredo | [CarlosJFigueiredo](https://github.com/CarlosJFigueiredo) |
| Bernardo Alvim | [alvimdev](https://github.com/alvimdev) |
| Mateus Araujo | [mateusdsoc](https://github.com/mateusdsoc) |
| Gabriela Alvarenga | [gabialvarenga](https://github.com/gabialvarenga) |
| Marcos Alberto | [marcosffp](https://github.com/marcosffp) |
| Rafael Moura | [RafaelMouraG](https://github.com/RafaelMouraG) |
| Guilherme Vieira | [GuilhermeVieira05](https://github.com/GuilhermeVieira05) |

---

<div align="center">
  <img width="70%" alt="pucminas" src="image/banner-institucional.svg"/>
</div>
<p align="center">Fonte do banner: <a href="https://github.com/joaopauloaramuni">João Paulo Carneiro Aramuni</a></p>

---
