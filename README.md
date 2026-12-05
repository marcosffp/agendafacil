# AgendaFácil

API REST de agendamento de serviços, desenvolvida para o Trabalho Final de Teste de Software (BDD, Fault Injection e Teste de Desempenho).

> Estado atual: **Macro 1 (Fundação) concluído**. Este README cresce a cada macro e é finalizado no M8.

## Funcionalidades

RF01 a RF05 e RN01 a RN07 (detalhes em [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md)). No M1 só existe `GET /services` (versão mínima para validar a pilha); as demais rotas entram no M2 e no M3.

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
```

Endereços com a aplicação rodando:

- Swagger UI: http://localhost:8080/swagger-ui.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs
- Serviços: http://localhost:8080/services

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

# k6
cd desempenho && k6 run smoke.js
```

Sem Docker, o banco fica em `./data/agendafacil.mv.db`. Apagar a pasta `data/` zera o banco.

## Testes

| Tipo | Onde | Comando |
| --- | --- | --- |
| Unitários (conflito, horário, relógio) | `src/test/java/com/agendafacil/agenda`, `config` | `docker compose run --rm test test -Dtest='PeriodoTest,HorarioDeFuncionamentoTest,ClockConfigTest'` |
| Integração (tratador de erros) | `src/test/java/com/agendafacil/error` | `docker compose run --rm test test -Dtest=GlobalExceptionHandlerTest` |
| BDD (Cucumber) | `src/test/resources/features`, `src/test/java/com/agendafacil/bdd` | `docker compose run --rm test test -Dtest=RunCucumberTest` |

Relatório do Cucumber: `target/cucumber-report.html`, gerado a cada execução.

Os testes de integração sobem a aplicação em porta aleatória, usam H2 em memória com nome único por contexto, relógio fixo em `2027-03-01T09:00` (fuso America/Sao_Paulo) e limpam o banco antes de cada teste. A classe base é `src/test/java/com/agendafacil/support/IntegrationTestBase.java`.

## Documentação

- [docs/contrato.md](docs/contrato.md): rotas, campos, formato de datas, códigos de erro e mapeamento das exceções
- [docs/regras-e-decisoes.md](docs/regras-e-decisoes.md): RN01 a RN07 e decisões da equipe
- [docs/roteiro-video.md](docs/roteiro-video.md): roteiro dos trechos do vídeo

## Evidências

- [evidencias/fundacao/](evidencias/fundacao/): persistência entre reinícios, Swagger no ar, k6 mínimo e execução dos testes
- `evidencias/api/`, `evidencias/bdd/`, `evidencias/falhas/`, `evidencias/desempenho/`: preenchidas nos próximos macros

## Vídeo

_Link adicionado no M8._

## Integrantes

_A preencher._
