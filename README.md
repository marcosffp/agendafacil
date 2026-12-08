# AgendaFácil

API REST de agendamento de serviços, desenvolvida para o Trabalho Final de Teste de Software (BDD, Fault Injection e Teste de Desempenho).

O AgendaFácil atende um pequeno negócio com **uma agenda única** (um atendimento por vez, das 08:00 às 18:00): o cliente consulta os serviços oferecidos e os horários livres, agenda um horário e pode cancelá-lo. Não há interface gráfica; a API é usada pelo Swagger, por `curl` ou pelos testes. Os dados ficam num banco **H2 em arquivo** (no Docker, dentro do volume `agendafacil-data`), então sobrevivem a reinícios.

> **Estado atual:** implementação, testes, experimentos de desempenho e documentação concluídos. **Versão final: tag `v1.2.1`.** Falta gravar e publicar o vídeo (seção [Vídeo](#vídeo)).

![Resumo do relatório do Cucumber: 17 de 17 execuções aprovadas (11 cenários, que viram 17 execuções contando os exemplos)](evidencias/bdd/prints/00-resumo-cucumber.png)

## Versões

| Tag | Papel |
| --- | --- |
| [`v1.0`](https://github.com/marcosffp/agendafacil/releases/tag/v1.0) (`cd900cd`) | Versão **medida** nos testes de desempenho |
| [`v1.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.1) (`eb1706e`) | Versão final anterior (substituída pela `v1.2`) |
| [`v1.2`](https://github.com/marcosffp/agendafacil/releases/tag/v1.2) (`878f415`) | Versão final anterior (substituída pela `v1.2.1`): completou no BDD a cobertura de RN01 (sem nome) e RN05 (agendamento inexistente), corrigiu as evidências de BDD e Fault Injection e salvou um log por contraprova |
| [`v1.2.1`](https://github.com/marcosffp/agendafacil/releases/tag/v1.2.1) | Versão **final** (entrega e gravação do vídeo): corrige um defeito de entrada na criação (data inexistente, como `2027-02-29`, era gravada em outro dia com 201) e outras entradas que escapavam da validação, e acerta a documentação apontada na auditoria final |

A tag `v1.2` foi recriada uma vez: o primeiro ponteiro (`61dfc25`) foi substituído por `878f415`, que tem os logs das contraprovas. O Git não atualiza uma tag que já existe localmente; quem buscou a `v1.2` antes disso precisa de `git fetch origin "+refs/tags/v1.2:refs/tags/v1.2"`.

Da `v1.0` até a `v1.2` mudaram só testes, documentação, evidências e o script k6 (que ganhou `thresholds`, sem mudar a carga). A `v1.2.1` é a primeira correção de defeito depois da versão medida. Ela muda a leitura do corpo do `POST /appointments` e o tratador de erros. Nenhum desses trechos é executado pelo endpoint medido no M7 (`GET /appointments/availability`, que não tem corpo), e a `v1.0` e a `v1.2.1`, medidas alternadas na mesma sessão, não mostraram diferença entre si ([docs/desempenho.md](docs/desempenho.md#versão-medida)). Para ver o que mudou na aplicação:

```bash
git diff --stat v1.0 v1.2.1 -- src/main pom.xml Dockerfile docker-compose.yml
```

Um clone da `v1.0` tem 173 testes; a `v1.1`, 174; a `v1.2`, 176; a `v1.2.1`, 186 (10 testes novos da correção).

## Funcionalidades

Foram implementados os 5 requisitos funcionais do enunciado (RF01 a RF05) e as 7 regras de negócio sugeridas (RN01 a RN07), com 8 decisões da equipe que as completam. Detalhes em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md); rotas, campos e erros em [docs/contrato.md](docs/contrato.md).

| Rota | RF | O que faz |
| --- | --- | --- |
| `GET /services` | RF01 | Lista os serviços: nome, descrição, preço e duração |
| `POST /appointments` | RF02 | Cria um agendamento (nome e contato do cliente, serviço e início), já confirmado |
| `GET /appointments` | RF03 | Lista todos os agendamentos, inclusive os cancelados |
| `GET /appointments/{id}` | RF03 | Consulta um agendamento |
| `PATCH /appointments/{id}/cancel` | RF04 | Cancela um agendamento ativo e libera o horário |
| `GET /appointments/availability?serviceId=&date=` | RF05 | Horários livres de um serviço numa data, sem conflito com agendamentos ativos |

| Regra | Resumo |
| --- | --- |
| RN01 | Nome e contato do cliente são obrigatórios |
| RN02 | Só serviços cadastrados podem ser agendados |
| RN03 | Não se agenda no passado |
| RN04 | Dois agendamentos ativos não podem se sobrepor (considerando a duração; encostar não é conflito) |
| RN05 | Só se cancela agendamento existente e ainda não cancelado |
| RN06 | O cancelamento libera o horário |
| RN07 | O agendamento só é confirmado depois de todas as validações, numa única transação |

Exemplos (com a aplicação rodando):

```bash
curl -s localhost:8080/services
curl -s localhost:8080/appointments
curl -s "localhost:8080/appointments/availability?serviceId=1&date=2027-03-10"

# criar (201 + cabeçalho Location) e cancelar (200)
curl -si -X POST localhost:8080/appointments -H 'Content-Type: application/json' \
  -d '{"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00"}'
curl -s -X PATCH localhost:8080/appointments/1/cancel
```

No Windows (PowerShell), use `curl.exe` e aspas duplas escapadas no `-d`, ou faça as requisições pelo Swagger.

Duas requisições simultâneas para o mesmo horário nunca são aceitas juntas: a criação passa por um lock único (decisão 7 em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md)).

## Tecnologias e versões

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

## Organização do código

| Pasta | Conteúdo |
| --- | --- |
| `src/main/java/com/agendafacil/web` | Controllers REST e formatos de entrada e saída (DTOs) |
| `src/main/java/com/agendafacil/agenda` | Regras de negócio: criação, cancelamento, consultas, disponibilidade, conflito e proteção contra concorrência |
| `src/main/java/com/agendafacil/domain`, `repository` | Entidades JPA (`Service`, `Appointment`) e acesso ao banco |
| `src/main/java/com/agendafacil/error` | Códigos de erro e tratador global (formato `{code, message}`) |
| `src/main/java/com/agendafacil/config`, `carga` | Relógio (`Clock`), carga inicial dos serviços e gerador da massa de desempenho (perfil `carga`) |
| `src/test` | Testes unitários, de integração, de concorrência, BDD (`features/` e `bdd/`) e de Fault Injection (`falhas/`) |
| `desempenho/` | Scripts k6 e resultados brutos das rodadas |
| `docs/` | Documentação de cada desafio, contrato da API, regras, roteiro do vídeo |
| `evidencias/` | Prints e saídas registradas das execuções |

## Pré-requisitos

- **Opção recomendada:** Docker com Docker Compose v2. Nada mais precisa ser instalado.
- Opção sem Docker: JDK 21 (o Maven é baixado pelo wrapper) e k6.

## Como rodar com Docker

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

### Teste de desempenho (M7)

Endpoint medido: `GET /appointments/availability?serviceId=1&date=2027-03-10`, com a massa do perfil `carga`. Script: [`desempenho/carga.js`](desempenho/carga.js). São testes de carga: experimento A com 10 VUs por 1 minuto e experimento B com 30 VUs por 1 minuto, cada VU com pausa de 0,1 s entre as requisições. Foram 3 rodadas de cada, alternando A e B. A partir da `v1.1`, o script declara como `thresholds` um SLO de referência didática (p95 < 2 s e erros < 1%); o enunciado não fixa meta de desempenho, e os `thresholds` não mudam a carga. Método, tipo de teste, SLO, resultados e análise em [docs/desempenho.md](docs/desempenho.md).

O projeto Compose `agendafacil-carga` (`-p`) isola a medição do volume de dados do perfil padrão. A variável `SPRING_PROFILES_ACTIVE=carga` precisa estar definida também no `run` do k6, senão o Compose recria a aplicação no perfil padrão. Nesse caso o teste **não** aborta (o volume do projeto ainda tem os 567 registros), mas mede uma JVM recém-criada, sem aquecimento e fora do perfil `carga`: o resultado não é comparável.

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

Sem Docker: subir com o perfil `carga` (abaixo) e rodar `cd desempenho && k6 run -e VUS=10 -e NOME=teste-A carga.js`. Cada execução grava `desempenho/resultados/<NOME>.json` (tudo) e `<NOME>-resumo.json` (tempo médio, p95, RPS e taxa de erros). O script baixa o `textSummary` de `jslib.k6.io`; sem internet, remover esse `import` e a linha `stdout` do `handleSummary`.

No Windows (PowerShell), o perfil `carga` é definido antes do comando: `$env:SPRING_PROFILES_ACTIVE="carga"; docker compose up -d --build app`. Depois de medir, `docker compose down` e subir de novo sem a variável volta ao perfil padrão (mas o banco ficou com a massa; `docker compose down -v` apaga).

Endereços com a aplicação rodando:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Serviços: http://localhost:8080/services
- Disponibilidade: http://localhost:8080/appointments/availability?serviceId=1&date=2027-03-10

No Windows, os comandos `docker compose` funcionam iguais no PowerShell e no Prompt de Comando. As exceções são as variáveis de ambiente (`VAR=x comando` e `export`; no PowerShell, `$env:VAR="x"`, e no cmd, `set VAR=x`, sempre numa linha antes do comando) e o `grep` (no PowerShell, `Select-String`; no cmd, `findstr`); no Git Bash tudo funciona como está escrito.

Observação para Linux nativo: o container do k6 roda como o usuário `k6` (uid 12345) e grava os resultados em `desempenho/resultados/`, que é uma pasta do host. Se a gravação falhar por permissão, liberar a pasta com `chmod o+w desempenho/resultados`. No Docker Desktop (Windows e macOS) isso não é necessário.

Observação para Linux: o container de testes roda como root e escreve em `target/` na pasta do projeto. Se depois precisar apagar `target/` sem Docker, use `sudo rm -rf target` ou rode `docker compose run --rm --entrypoint rm test -rf target`.

## Como rodar sem Docker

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

## Testes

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

Total: **186 testes** (`docker compose run --rm test`), dos quais 17 são execuções do Cucumber (11 cenários: C1 a C10 e o de RF01; 17 execuções contando os exemplos) e 6 são de Fault Injection.

Relatório do Cucumber: `target/cucumber-report.html`, gerado a cada execução.

Os testes de integração sobem a aplicação em porta aleatória, usam H2 em memória com nome único por contexto, relógio parado em `2027-03-01T09:00` (fuso America/Sao_Paulo) e limpam o banco antes de cada teste. O relógio é o `RelogioDeTeste` (`src/test/java/com/agendafacil/support/`): um teste pode avançá-lo (o C7 do BDD faz isso) e ele volta às 09:00 antes de cada teste e de cada cenário. A classe base é `src/test/java/com/agendafacil/support/IntegrationTestBase.java`.

## Limitações conhecidas

- **Uma instância.** A proteção contra agendamentos simultâneos no mesmo horário é um lock em memória: vale para uma única instância da aplicação ([decisão 7](docs/regras-e-decisoes.md)).
- **H2.** Adequado ao trabalho; um ambiente real pediria um banco como PostgreSQL.
- **Fault Injection de nível micro.** As falhas são simuladas com dublês do Mockito dentro da aplicação; não há queda real do banco ([limitações](docs/fault-injection.md#limitações)).
- **Desempenho.** Os experimentos são testes de carga com pausa entre requisições: não medem a capacidade máxima, e o k6 rodou na mesma máquina da aplicação ([limitações](docs/desempenho.md#limitações)).
- **Datas.** A massa do perfil `carga` começa em 2027-03-01 e o perfil se recusa a subir a partir dessa data, porque não se agenda no passado (RN03); depois dela, é preciso avançar a data da massa e a consultada pelo script ([docs/desempenho.md](docs/desempenho.md#massa-de-dados)). Os testes automatizados não dependem da data, porque usam um relógio fixo.
- Sem autenticação e sem interface gráfica (o enunciado não os exige).

## Documentação

- [docs/contrato.md](docs/contrato.md): rotas, campos, formato de datas, códigos de erro e mapeamento das exceções
- [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md): RN01 a RN07 e decisões da equipe
- [docs/bdd.md](docs/bdd.md): os 10 cenários BDD de criação e cancelamento (C1 a C10; com o de RF01, são 11), a regra que cada um cobre e como os steps funcionam
- [docs/fault-injection.md](docs/fault-injection.md): os 5 cenários de injeção de falhas, com a ficha de 6 itens de cada um, limitações e melhorias
- [docs/desempenho.md](docs/desempenho.md): versão medida (`v1.0`), massa de dados, método, tipo de teste (carga), SLO de referência, resultados das 6 rodadas, análise, limitações e melhorias
- [docs/roteiro-video.md](docs/roteiro-video.md): roteiro completo do vídeo (os 5 pontos do enunciado) e checklist operacional da gravação
- [docs/planejamento/plano-de-execucao-v3.md](docs/planejamento/plano-de-execucao-v3.md): plano de execução (documento histórico, não representa o estado atual)

## Entregáveis do enunciado

| Entregável (enunciado) | Onde está |
| --- | --- |
| Código-fonte da aplicação (API REST com persistência) | [`src/main`](src/main), [docs/contrato.md](docs/contrato.md) |
| Documentação das funcionalidades escolhidas | [Funcionalidades](#funcionalidades), [docs/contrato.md](docs/contrato.md) |
| Regras de negócio consideradas | [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md) |
| BDD: descrição dos cenários, código e evidências | [docs/bdd.md](docs/bdd.md), [`src/test/resources/features`](src/test/resources/features), [`src/test/java/com/agendafacil/bdd`](src/test/java/com/agendafacil/bdd), [evidencias/bdd/](evidencias/bdd/) |
| Fault Injection: pontos de injeção, código, evidências das falhas e análise com melhorias | [docs/fault-injection.md](docs/fault-injection.md), [`InjecaoDeFalhasTest.java`](src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java), [evidencias/falhas/](evidencias/falhas/) |
| Desempenho: scripts, evidências, métricas, comparação e melhorias | [`desempenho/carga.js`](desempenho/carga.js), [desempenho/resultados/](desempenho/resultados/), [docs/desempenho.md](docs/desempenho.md), [evidencias/desempenho/](evidencias/desempenho/) |
| Evidências de execução dos testes | [Evidências](#evidências) (prints e saídas registradas) |
| Instruções de instalação, configuração e execução | este README |
| Vídeo demonstrativo | [Vídeo](#vídeo) (pendente) e [docs/roteiro-video.md](docs/roteiro-video.md) |

## Evidências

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

## Vídeo

**PENDENTE:** `<LINK DO VÍDEO — preencher depois da publicação>`

Ainda não gravado. Deve ser gravado a partir da tag `v1.2.1`, seguindo [docs/roteiro-video.md](docs/roteiro-video.md). Antes de publicar o link aqui, testar o acesso numa janela anônima.

## Integrantes

| Integrante | GitHub |
| --- | --- |
| Carlos Figueiredo | [CarlosJFigueiredo](https://github.com/CarlosJFigueiredo) |
| Bernardo Alvim | [alvimdev](https://github.com/alvimdev) |
| Mateus Araujo | [mateusdsoc](https://github.com/mateusdsoc) |
| Gabriela Alvarenga | [gabialvarenga](https://github.com/gabialvarenga) |
| Marcos Alberto | [marcosffp](https://github.com/marcosffp) |
| Rafael Moura | [RafaelMouraG](https://github.com/RafaelMouraG) |
| Guilherme Vieira | [GuilhermeVieira05](https://github.com/GuilhermeVieira05) |
