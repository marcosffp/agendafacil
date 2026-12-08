# Prints do Swagger - M3 (agendar e cancelar)

Capturas do Swagger UI da aplicação real (Docker, branch `m3-agendar-cancelar`), com cada requisição executada pelo **Try it out**. Feitas logo depois de [../m3-agendar-cancelar.md](../m3-agendar-cancelar.md), no mesmo banco: Ana 10:00 (id 1), Bruno 14:00 cancelado (id 2), Caio Barba 16:00 (id 3), Elisa 11:00, Fabio 14:00 e um agendamento em 2027-03-11 10:00, todos em 2027-03-10 salvo o último. O `createdAt` mostra a data real da gravação, porque a aplicação usa o relógio do sistema (o relógio fixo só existe nos testes).

| Print | Requisição | Resultado |
| --- | --- | --- |
| [01-swagger-visao-geral.png](01-swagger-visao-geral.png) | Página inicial do Swagger | 6 rotas e os schemas, incluindo `CreateAppointment` |
| [02-post-criado-201.png](02-post-criado-201.png) | `POST` Gabriela 2027-03-12 10:00 | 201, `CONFIRMED`, `endAt` 11:00 e cabeçalho `location` (RF02, RN07) |
| [03-post-conflito-409.png](03-post-conflito-409.png) | `POST` 2027-03-10 10:30 | 409 `TIME_CONFLICT`, cruza Ana 10:00–11:00 (RN04) |
| [04-post-encostado-201.png](04-post-encostado-201.png) | `POST` 2027-03-12 11:00 | 201, encosta no fim da Gabriela (decisão 3) |
| [05-post-data-passada-400.png](05-post-data-passada-400.png) | `POST` 2020-01-01 10:00 | 400 `PAST_DATE` (RN03) |
| [06-post-fora-do-horario-400.png](06-post-fora-do-horario-400.png) | `POST` 2027-03-12 17:30 (60 min) | 400 `OUTSIDE_BUSINESS_HOURS`, terminaria 18:30 (decisão 2) |
| [07-post-sem-contato-400.png](07-post-sem-contato-400.png) | `POST` sem `clientContact` | 400 `VALIDATION_ERROR` "clientContact: é obrigatório" (RN01) |
| [08-post-servico-inexistente-404.png](08-post-servico-inexistente-404.png) | `POST` com `serviceId` 99 | 404 `SERVICE_NOT_FOUND` (RN02) |
| [09-patch-cancelado-200.png](09-patch-cancelado-200.png) | `PATCH /appointments/3/cancel` | 200, `CANCELLED` com `cancelledAt` (RF04) |
| [10-patch-ja-cancelado-409.png](10-patch-ja-cancelado-409.png) | `PATCH /appointments/3/cancel` de novo | 409 `ALREADY_CANCELLED` (RN05) |
| [11-patch-inexistente-404.png](11-patch-inexistente-404.png) | `PATCH /appointments/999/cancel` | 404 `APPOINTMENT_NOT_FOUND` (RN05) |
| [12-availability-apos-cancelar.png](12-availability-apos-cancelar.png) | `GET /appointments/availability?serviceId=1&date=2027-03-10` | 200: 15:30 e 16:00 voltaram depois do cancelamento da Barba das 16:00 (RN06) |
| [13-concorrencia-sem-lock.png](13-concorrencia-sem-lock.png) | `ConcorrenciaTest` com o lock removido (experimento) | Falha: até 8 POSTs aceitos para o mesmo horário e até 10 para horários sobrepostos |
| [14-concorrencia-com-lock.png](14-concorrencia-com-lock.png) | `ConcorrenciaTest` com o lock, 5 execuções seguidas | 20 testes passando em cada execução (cada rodada exige 1 aceito e 9 rejeitados) |

Os prints 13 e 14 não são do Swagger: mostram, em janela de terminal, as saídas registradas em [../m3-concorrencia.md](../m3-concorrencia.md).

## Como gerar de novo

Mesmo procedimento do M2 (Playwright usando o Google Chrome instalado na máquina). Os ids dos PATCHs supõem o estado de `m3-agendar-cancelar.md`, então rode antes os comandos daquele arquivo num banco zerado.

```bash
mkdir -p /tmp/prints && cp evidencias/api/prints-m3/gerar-prints.mjs /tmp/prints/
(cd /tmp/prints && npm init -y >/dev/null && npm i playwright-core@1.49.1)
node /tmp/prints/gerar-prints.mjs http://localhost:8080 "$PWD/evidencias/api/prints-m3"
```
