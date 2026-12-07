# AgendaFácil

API REST de agendamento de serviços, desenvolvida para o Trabalho Final de Teste de Software (BDD, Fault Injection e Teste de Desempenho).

> Estado atual: **Macro 6 (congelamento) concluído**. A versão medida no M7 e gravada no vídeo é a tag [`v1.0`](https://github.com/marcosffp/agendafacil/releases/tag/v1.0) (commit `cd900cd`). Depois dela, só entram correções de defeito (com nova tag) e documentação. Este README cresce a cada macro e é finalizado no M8.
>
> Revisão da auditoria (branch `marcosffp/validacao`, 2026-12-07): mudaram **só testes, evidências e documentação** (FI5, C3, C7 e a redação dos cenários BDD; ver [docs/bdd.md](docs/bdd.md) e [docs/fault-injection.md](docs/fault-injection.md)). O código de produção (`src/main`) continua idêntico ao da `v1.0`, então a versão medida no M7 não muda. Um clone da `v1.0` ainda traz os testes anteriores à revisão (173 testes); a branch atual tem 174.

## Funcionalidades

RF01 a RF05 e RN01 a RN07 (detalhes em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md)).

| Rota | RF | Estado |
| --- | --- | --- |
| `GET /services` | RF01 | pronta (M2) |
| `GET /appointments` | RF03 | pronta (M2) |
| `GET /appointments/{id}` | RF03 | pronta (M2) |
| `GET /appointments/availability?serviceId=&date=` | RF05 | pronta (M2) |
| `POST /appointments` | RF02 | pronta (M3) |
| `PATCH /appointments/{id}/cancel` | RF04 | pronta (M3) |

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

Plano B de versões: **não foi usado**. A pilha principal subiu com Swagger e um cenário Cucumber passando dentro do limite do gatilho.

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
SPRING_PROFILES_ACTIVE=carga docker compose up -d --build app     # Linux / macOS
docker compose logs -f app
```

### Teste de desempenho (M7)

Endpoint medido: `GET /appointments/availability?serviceId=1&date=2027-03-10`, com a massa do perfil `carga`. Script: [`desempenho/carga.js`](desempenho/carga.js). Experimento A: 10 VUs por 1 minuto; experimento B: 30 VUs por 1 minuto. São 3 rodadas de cada, alternando A e B. Método completo e resultados em [docs/desempenho.md](docs/desempenho.md).

O projeto Compose `agendafacil-carga` (`-p`) isola a medição do volume de dados do perfil padrão. A variável `SPRING_PROFILES_ACTIVE=carga` precisa estar definida também no `run` do k6, senão o Compose recria a aplicação no perfil padrão.

```bash
# Linux / macOS (no PowerShell: $env:SPRING_PROFILES_ACTIVE="carga" antes dos comandos)
export SPRING_PROFILES_ACTIVE=carga

# Cada rodada: reiniciar a aplicação (zera o banco e gera a massa de novo) e esperar "MASSA PRONTA"
docker compose -p agendafacil-carga rm -sf app
docker compose -p agendafacil-carga up -d --build app
docker compose -p agendafacil-carga logs app | grep "MASSA PRONTA"

# Aquecimento descartado (JIT do Java)
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e DURACAO=30s -e NOME=aquecimento carga.js

# Experimento (trocar por VUS=30 e NOME=B-rodadaN no experimento B)
docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e NOME=A-rodada1 carga.js

# Ao final
docker compose -p agendafacil-carga down -v
```

Sem Docker: subir com o perfil `carga` (abaixo) e rodar `cd desempenho && k6 run -e VUS=10 -e NOME=A-rodada1 carga.js`. Cada execução grava `desempenho/resultados/<NOME>.json` (tudo) e `<NOME>-resumo.json` (tempo médio, p95, RPS e taxa de erros). O script baixa o `textSummary` de `jslib.k6.io`; sem internet, remover esse `import` e a linha `stdout` do `handleSummary`.

No Windows (PowerShell), o perfil `carga` é definido antes do comando: `$env:SPRING_PROFILES_ACTIVE="carga"; docker compose up -d --build app`. Depois de medir, `docker compose down` e subir de novo sem a variável volta ao perfil padrão (mas o banco ficou com a massa; `docker compose down -v` apaga).

Endereços com a aplicação rodando:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Serviços: http://localhost:8080/services
- Disponibilidade: http://localhost:8080/appointments/availability?serviceId=1&date=2027-03-10

No Windows os mesmos comandos funcionam no PowerShell ou no Prompt de Comando.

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
cd desempenho && k6 run -e VUS=10 -e NOME=A-rodada1 carga.js   # M7, com o perfil carga no ar
```

Sem Docker, o banco fica em `./data/agendafacil.mv.db`. Apagar a pasta `data/` zera o banco.

## Testes

| Tipo | Onde | Comando |
| --- | --- | --- |
| Unitários (conflito, horário, grade de horários, relógio) | `src/test/java/com/agendafacil/agenda`, `config` | `docker compose run --rm test test -Dtest='PeriodoTest,HorarioDeFuncionamentoTest,GradeDeHorariosTest,ClockConfigTest'` |
| Integração (tratador de erros) | `src/test/java/com/agendafacil/error` | `docker compose run --rm test test -Dtest=GlobalExceptionHandlerTest` |
| Integração (consultas RF01, RF03, RF05 e erros de entrada) | `src/test/java/com/agendafacil/web` | `docker compose run --rm test test -Dtest='ServiceControllerTest,AppointmentQueryTest,AvailabilityTest,ConsultasErrosDeEntradaTest'` |
| Integração (criação RF02 e cancelamento RF04) | `src/test/java/com/agendafacil/web` | `docker compose run --rm test test -Dtest='AppointmentCreationTest,AppointmentCancelTest'` |
| Concorrência (10 threads, 5 rodadas por cenário) | `src/test/java/com/agendafacil/web/ConcorrenciaTest.java` | `docker compose run --rm test test -Dtest=ConcorrenciaTest` |
| BDD (Cucumber, 9 cenários de criação e cancelamento) | `src/test/resources/features`, `src/test/java/com/agendafacil/bdd` | `docker compose run --rm test test -Dtest=RunCucumberTest` |
| Fault Injection (5 cenários e 1 variante, Mockito `@MockitoSpyBean`) | `src/test/java/com/agendafacil/falhas/InjecaoDeFalhasTest.java` | `docker compose run --rm test test -Dtest=InjecaoDeFalhasTest` |
| Gerador da massa de desempenho (perfil `carga`) | `src/test/java/com/agendafacil/carga/GeradorDeMassaTest.java` | `docker compose run --rm test test -Dtest=GeradorDeMassaTest` |

Relatório do Cucumber: `target/cucumber-report.html`, gerado a cada execução.

Os testes de integração sobem a aplicação em porta aleatória, usam H2 em memória com nome único por contexto, relógio parado em `2027-03-01T09:00` (fuso America/Sao_Paulo) e limpam o banco antes de cada teste. O relógio é o `RelogioDeTeste` (`src/test/java/com/agendafacil/support/`): um teste pode avançá-lo (o C7 do BDD faz isso) e ele volta às 09:00 antes de cada teste e de cada cenário. A classe base é `src/test/java/com/agendafacil/support/IntegrationTestBase.java`.

## Documentação

- [docs/contrato.md](docs/contrato.md): rotas, campos, formato de datas, códigos de erro e mapeamento das exceções
- [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md): RN01 a RN07 e decisões da equipe
- [docs/bdd.md](docs/bdd.md): os 9 cenários BDD, a regra que cada um cobre e como os steps funcionam
- [docs/fault-injection.md](docs/fault-injection.md): os 5 cenários de injeção de falhas, com a ficha de 6 itens de cada um, limitações e melhorias
- [docs/desempenho.md](docs/desempenho.md): versão congelada (`v1.0` e hash), massa de dados, método, resultados das 6 rodadas, análise, limitações e melhorias
- [docs/roteiro-video.md](docs/roteiro-video.md): roteiro dos trechos do vídeo

## Evidências

- [evidencias/fundacao/](evidencias/fundacao/): persistência entre reinícios, Swagger no ar, k6 mínimo e execução dos testes
- [evidencias/api/m2-consultas.md](evidencias/api/m2-consultas.md): rotas de consulta na aplicação real (serviços, agendamentos, disponibilidade com ativo, cancelado e outro serviço, erros e Swagger); [prints-m2/](evidencias/api/prints-m2/): prints do Swagger com as requisições executadas; [m2-testes.log](evidencias/api/m2-testes.log): 89 testes passando no Docker
- [evidencias/api/m3-agendar-cancelar.md](evidencias/api/m3-agendar-cancelar.md): criação e cancelamento na aplicação real (201 com `Location`, conflitos, encostado, todos os erros, RN06 e 10 requisições paralelas); [prints-m3/](evidencias/api/prints-m3/): prints do Swagger com POST e PATCH; [m3-concorrencia.md](evidencias/api/m3-concorrencia.md): teste de concorrência sem o lock (falha) e com o lock (5 execuções seguidas); [m3-testes.log](evidencias/api/m3-testes.log): 152 testes passando no Docker
- [evidencias/bdd/](evidencias/bdd/): relatório HTML do Cucumber, saída do terminal com os 9 cenários aprovados (14 execuções), a suíte completa com 174 testes passando e a contraprova (regressões que os cenários detectam)
- [evidencias/falhas/](evidencias/falhas/): estado observado antes, dentro da transação, depois e na recuperação de cada falha, a contraprova (regressões que os testes detectam), a saída da classe de Fault Injection e a suíte completa passando (174 testes)
- [evidencias/desempenho/m6-massa.md](evidencias/desempenho/m6-massa.md): massa do perfil `carga` (567 registros, 2 horários livres por dia) gerada na aplicação real
- [evidencias/congelamento/](evidencias/congelamento/): clone limpo da `v1.0`: 173 testes passando e aplicação no perfil padrão e no perfil `carga`
- [evidencias/desempenho/](evidencias/desempenho/): M7, execução das 6 rodadas a partir do clone limpo da `v1.0`, uso de CPU e memória e prints

## Vídeo

_Link adicionado no M8._

## Integrantes

_A preencher._
