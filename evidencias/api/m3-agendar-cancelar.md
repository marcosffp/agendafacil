# Evidência M3 - agendar, cancelar e concorrência (RF02, RF04) (2026-12-04 22:12 -0300)

Aplicação real no Docker (imagem `agendafacil:dev` da branch `m3-agendar-cancelar`), na porta 18080 e num volume descartável (`agendafacil-evidencia-m3`), para não mexer no banco de quem roda o projeto. Banco começa sem agendamentos; os serviços são os da carga inicial (1 Corte 60 min, 2 Barba 30 min, 4 Coloração 120 min).
Diferente do M2, todos os agendamentos abaixo foram criados e cancelados **pela própria API**.

## RF02 - criar (201, CONFIRMED e cabeçalho Location)

$ curl -si -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00"}'
```http
HTTP/1.1 201 
Location: http://localhost:18080/appointments/1
Content-Type: application/json
{"id":1,"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00","endAt":"2027-03-10T11:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
```

$ curl -s http://localhost:18080/appointments/1
```json
{"id":1,"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00","endAt":"2027-03-10T11:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
(HTTP 200)
```

Mais dois agendamentos para a demonstração: Bruno às 14:00 (será cancelado) e Caio na Barba às 16:00.

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00"}'
```json
{"id":2,"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
(HTTP 201)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Caio Rocha","clientContact":"caio@email.com","serviceId":2,"startAt":"2027-03-10T16:00"}'
```json
{"id":3,"clientName":"Caio Rocha","clientContact":"caio@email.com","serviceId":2,"startAt":"2027-03-10T16:00","endAt":"2027-03-10T16:30","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
(HTTP 201)
```

## RN04 - conflito (409) e decisão 3 - encostar não é conflito

Existe Ana em 10:00–11:00. Exato, parcial depois e parcial antes são rejeitados; 11:00 encosta e é aceito. Agenda única: a Coloração (120 min) às 15:00 cruzaria a Barba das 16:00.

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Davi","clientContact":"davi@email.com","serviceId":1,"startAt":"2027-03-10T10:00"}'
```json
{"code":"TIME_CONFLICT","message":"Horário não está disponível"}
(HTTP 409)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Davi","clientContact":"davi@email.com","serviceId":1,"startAt":"2027-03-10T10:30"}'
```json
{"code":"TIME_CONFLICT","message":"Horário não está disponível"}
(HTTP 409)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Davi","clientContact":"davi@email.com","serviceId":1,"startAt":"2027-03-10T09:30"}'
```json
{"code":"TIME_CONFLICT","message":"Horário não está disponível"}
(HTTP 409)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Davi","clientContact":"davi@email.com","serviceId":4,"startAt":"2027-03-10T15:00"}'
```json
{"code":"TIME_CONFLICT","message":"Horário não está disponível"}
(HTTP 409)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Elisa","clientContact":"elisa@email.com","serviceId":1,"startAt":"2027-03-10T11:00"}'
```json
{"id":4,"clientName":"Elisa","clientContact":"elisa@email.com","serviceId":1,"startAt":"2027-03-10T11:00","endAt":"2027-03-10T12:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
(HTTP 201)
```

## Erros de validação da criação (nenhum 500, nada gravado)

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","serviceId":1,"startAt":"2027-03-10T10:00"}'
```json
{"code":"VALIDATION_ERROR","message":"clientContact: é obrigatório"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"  ","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00"}'
```json
{"code":"VALIDATION_ERROR","message":"clientName: é obrigatório"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","clientContact":"ana@email.com","serviceId":1,"startAt":"2020-01-01T10:00"}'
```json
{"code":"PAST_DATE","message":"Horário no passado: 2020-01-01T10:00"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T17:30"}'
```json
{"code":"OUTSIDE_BUSINESS_HOURS","message":"Fora do horário de funcionamento (08:00 às 18:00): 2027-03-10T17:30 a 2027-03-10T18:30"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T07:00"}'
```json
{"code":"OUTSIDE_BUSINESS_HOURS","message":"Fora do horário de funcionamento (08:00 às 18:00): 2027-03-10T07:00 a 2027-03-10T08:00"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","clientContact":"ana@email.com","serviceId":99,"startAt":"2027-03-10T10:00"}'
```json
{"code":"SERVICE_NOT_FOUND","message":"Serviço 99 não encontrado"}
(HTTP 404)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana","clientContact":"ana@email.com","serviceId":1,"startAt":"10/03/2027 10:00"}'
```json
{"code":"VALIDATION_ERROR","message":"Corpo da requisição ilegível: JSON malformado ou campo com formato inválido (datas no formato yyyy-MM-dd'T'HH:mm)"}
(HTTP 400)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Ana",'
```json
{"code":"VALIDATION_ERROR","message":"Corpo da requisição ilegível: JSON malformado ou campo com formato inválido (datas no formato yyyy-MM-dd'T'HH:mm)"}
(HTTP 400)
```

## RF04 - cancelar (200), RN05 (404 e 409) e RN06 (horário liberado)

$ curl -s -X PATCH http://localhost:18080/appointments/2/cancel
```json
{"id":2,"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CANCELLED","createdAt":"2026-12-04T22:12","cancelledAt":"2026-12-04T22:12"}
(HTTP 200)
```

$ curl -s -X PATCH http://localhost:18080/appointments/2/cancel
```json
{"code":"ALREADY_CANCELLED","message":"Agendamento 2 já está cancelado"}
(HTTP 409)
```

$ curl -s -X PATCH http://localhost:18080/appointments/999/cancel
```json
{"code":"APPOINTMENT_NOT_FOUND","message":"Agendamento 999 não encontrado"}
(HTTP 404)
```

$ curl -s -X PATCH http://localhost:18080/appointments/abc/cancel
```json
{"code":"VALIDATION_ERROR","message":"Valor inválido para 'id': abc"}
(HTTP 400)
```

RN06: o horário das 14:00 do agendamento cancelado volta à disponibilidade e aceita um novo agendamento.

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=1&date=2027-03-10'
```json
{"serviceId":1,"date":"2027-03-10","durationMinutes":60,"slots":[{"startAt":"2027-03-10T08:00","endAt":"2027-03-10T09:00"},{"startAt":"2027-03-10T08:30","endAt":"2027-03-10T09:30"},{"startAt":"2027-03-10T09:00","endAt":"2027-03-10T10:00"},{"startAt":"2027-03-10T12:00","endAt":"2027-03-10T13:00"},{"startAt":"2027-03-10T12:30","endAt":"2027-03-10T13:30"},{"startAt":"2027-03-10T13:00","endAt":"2027-03-10T14:00"},{"startAt":"2027-03-10T13:30","endAt":"2027-03-10T14:30"},{"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00"},{"startAt":"2027-03-10T14:30","endAt":"2027-03-10T15:30"},{"startAt":"2027-03-10T15:00","endAt":"2027-03-10T16:00"},{"startAt":"2027-03-10T16:30","endAt":"2027-03-10T17:30"},{"startAt":"2027-03-10T17:00","endAt":"2027-03-10T18:00"}]}
(HTTP 200)
```

$ curl -s -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Fabio","clientContact":"fabio@email.com","serviceId":1,"startAt":"2027-03-10T14:00"}'
```json
{"id":5,"clientName":"Fabio","clientContact":"fabio@email.com","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}
(HTTP 201)
```

## Concorrência (decisão 7) na aplicação real

10 requisições disparadas em paralelo (`xargs -P 10`) para o mesmo horário, 2027-03-11T10:00:

$ seq 1 10 | xargs -P 10 -I{} curl -s -o /dev/null -w '%{http_code}
' -X POST http://localhost:18080/appointments -H 'Content-Type: application/json' -d '{"clientName":"Cliente {}","clientContact":"c{}@email.com","serviceId":1,"startAt":"2027-03-11T10:00"}' | sort | uniq -c
```text
   1 201
   9 409
```

## Estado final

$ curl -s http://localhost:18080/appointments
```json
[{"id":1,"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00","endAt":"2027-03-10T11:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null},{"id":4,"clientName":"Elisa","clientContact":"elisa@email.com","serviceId":1,"startAt":"2027-03-10T11:00","endAt":"2027-03-10T12:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null},{"id":2,"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CANCELLED","createdAt":"2026-12-04T22:12","cancelledAt":"2026-12-04T22:12"},{"id":5,"clientName":"Fabio","clientContact":"fabio@email.com","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null},{"id":3,"clientName":"Caio Rocha","clientContact":"caio@email.com","serviceId":2,"startAt":"2027-03-10T16:00","endAt":"2027-03-10T16:30","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null},{"id":6,"clientName":"Cliente 1","clientContact":"c1@email.com","serviceId":1,"startAt":"2027-03-11T10:00","endAt":"2027-03-11T11:00","status":"CONFIRMED","createdAt":"2026-12-04T22:12","cancelledAt":null}]
(HTTP 200)
```

