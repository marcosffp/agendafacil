# Evidências do Macro 1 - Fundação

## Prints

Prints em janela de terminal com as saídas reais registradas nesta pasta (o cabeçalho de cada print diz o arquivo de origem).

| Print | O que mostra |
| --- | --- |
| [prints/01-persistencia.png](prints/01-persistencia.png) | Subida, carga inicial, Swagger e OpenAPI 200, erro `{code, message}`, dados iguais após `restart` e após `down` + `up` |
| [prints/02-k6-smoke.png](prints/02-k6-smoke.png) | k6 mínimo contra `GET /services`, sem erros (linhas de download da imagem e de progresso omitidas) |
| [prints/03-testes-clone-limpo.png](prints/03-testes-clone-limpo.png) | Testes num clone limpo: 32 testes, 0 falhas, cenário Cucumber passando |

## Saídas em texto

| Arquivo | O que prova |
| --- | --- |
| `persistencia.md` | Aplicação sobe no Docker, carga inicial de serviços, Swagger e OpenAPI respondem 200, erro de rota no formato `{code, message}`, dados iguais depois de `restart` e depois de `down` + `up` (volume preservado, carga inicial não duplica) |
| `k6-smoke.txt` | k6 2.3.0 (container `grafana/k6`) rodando contra `GET /services` sem erros |
| `testes-clone-limpo.log` | `docker compose run --rm test` numa cópia limpa do repositório, com cache Maven vazio: 32 testes, 0 falhas, cenário Cucumber de exemplo passando |
