# Evidências M6 - Congelamento

Tag `v1.0` no commit `cd900cd7ac5a15d5d8587ba9e189c920eafddf87` (merge do PR #7), criada em 2026-12-07 depois de validar esse commit num clone limpo do GitHub, seguindo só o README. O clone usou `COMPOSE_PROJECT_NAME=agendafacil-v1`, que isola volumes (inclusive o cache do Maven, baixado do zero) e rede do ambiente de desenvolvimento.

| Print | O que mostra |
| --- | --- |
| [prints/01-clone-limpo-testes.png](prints/01-clone-limpo-testes.png) | Clone limpo do commit `cd900cd` (que recebeu a tag `v1.0` logo depois): `Tests run: 173, Failures: 0`, `BUILD SUCCESS` |
| [prints/02-clone-limpo-aplicacao.png](prints/02-clone-limpo-aplicacao.png) | Clone limpo do commit `cd900cd` (que recebeu a tag `v1.0` logo depois): aplicação no perfil padrão e no perfil `carga` (`MASSA PRONTA: 567 registros`) |

Prints em janela de terminal com as saídas reais registradas nesta pasta (o cabeçalho de cada print diz o arquivo de origem).

| Arquivo | Conteúdo |
| --- | --- |
| [clone-limpo-testes.log](clone-limpo-testes.log) | `docker compose run --rm test`: unitários, integração, concorrência, BDD, Fault Injection e gerador da massa, **173 testes passando** |
| [clone-limpo-aplicacao.log](clone-limpo-aplicacao.log) | Perfil padrão: serviços, Swagger (200), POST → 201 com `Location`, k6 mínimo sem erros, dados mantidos depois de `down`/`up`. Perfil `carga`: `MASSA PRONTA: 567 registros (504 CONFIRMED, 63 CANCELLED)` e disponibilidade de 2027-03-10 só com 12:00 e 17:00 |

Antes deste, o mesmo procedimento foi feito em `4480856` (main depois do PR #6): 171 testes passando e aplicação ok. Ele revelou que o gerador de massa do M7, que o plano coloca antes do congelamento, ainda não existia; o gerador entrou no PR #7 e só então a tag foi criada.
