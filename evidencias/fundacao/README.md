# Evidências do Macro 1 - Fundação

| Arquivo | O que prova |
| --- | --- |
| `persistencia.md` | Aplicação sobe no Docker, carga inicial de serviços, Swagger e OpenAPI respondem 200, erro de rota no formato `{code, message}`, dados iguais depois de `restart` e depois de `down` + `up` (volume preservado, carga inicial não duplica) |
| `k6-smoke.txt` | k6 2.3.0 (container `grafana/k6`) rodando contra `GET /services` sem erros |
| `testes-clone-limpo.log` | `docker compose run --rm test` numa cópia limpa do repositório, com cache Maven vazio: 32 testes, 0 falhas, cenário Cucumber de exemplo passando |
