# Prints do Swagger - M2 (consultas)

Capturas do Swagger UI da aplicação real (Docker, branch `m2-consultas`), com cada requisição executada pelo **Try it out**. Mesmos dados de [../m2-consultas.md](../m2-consultas.md): 3 agendamentos em 2027-03-10 (Ana 10:00 `CONFIRMED`, Bruno 14:00 `CANCELLED`, Caio 16:00 Barba `CONFIRMED`), inseridos direto no H2 porque o POST e o PATCH só existem no M3.

| Print | Requisição | Resultado |
| --- | --- | --- |
| [01-swagger-visao-geral.png](01-swagger-visao-geral.png) | Página inicial do Swagger | 4 rotas de consulta e os schemas |
| [02-get-services.png](02-get-services.png) | `GET /services` | 200, serviços com preço e duração (RF01) |
| [03-get-appointments.png](03-get-appointments.png) | `GET /appointments` | 200, inclui o cancelado com `cancelledAt` (RF03) |
| [04-get-appointment-por-id.png](04-get-appointment-por-id.png) | `GET /appointments/2` | 200, agendamento cancelado (RF03) |
| [05-availability-ok.png](05-availability-ok.png) | `GET /appointments/availability?serviceId=1&date=2027-03-10` | 200, 14 horários: sem 09:30–10:30 nem 15:30–16:00; 14:00 livre porque o agendamento foi cancelado (RF05, RN04, RN06) |
| [06-availability-data-passada-400.png](06-availability-data-passada-400.png) | `date=2020-01-01` | 400 `PAST_DATE` (RN03) |
| [07-availability-servico-inexistente-404.png](07-availability-servico-inexistente-404.png) | `serviceId=99` | 404 `SERVICE_NOT_FOUND` (RN02) |
| [08-availability-data-invalida-400.png](08-availability-data-invalida-400.png) | `date=10/03/2027` | 400 `VALIDATION_ERROR` |
| [09-get-appointment-inexistente-404.png](09-get-appointment-inexistente-404.png) | `GET /appointments/999` | 404 `APPOINTMENT_NOT_FOUND` |

## Como gerar de novo

Os prints são gerados por `gerar-prints.mjs` (Playwright usando o Google Chrome instalado na máquina):

```bash
# a partir da raiz do repositório, com a aplicação rodando em localhost:8080
mkdir -p /tmp/prints && cp evidencias/api/prints-m2/gerar-prints.mjs /tmp/prints/
(cd /tmp/prints && npm init -y >/dev/null && npm i playwright-core@1.49.1)
node /tmp/prints/gerar-prints.mjs http://localhost:8080 "$PWD/evidencias/api/prints-m2"
```

O script abre o Swagger, executa cada requisição pelo Try it out e recorta a imagem do topo da operação até o fim da resposta do servidor. Os prints 03, 04 e 05 dependem dos 3 agendamentos acima; a partir do M3 eles podem ser criados pelo POST e pelo PATCH antes de rodar o script.
