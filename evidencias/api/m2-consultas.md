# Evidência M2 - consultas (RF01, RF03, RF05) (2026-12-04 21:58 -0300)

Aplicação real no Docker (imagem `agendafacil:dev` da branch `m2-consultas`), num volume descartável (`agendafacil-evidencia-m2`), para não mexer no banco de quem roda o projeto.
Como o POST e o PATCH só existem no M3, os 3 agendamentos abaixo foram inseridos direto no H2 (com a aplicação parada), pelo `org.h2.tools.Shell`:

```text
ID | CLIENT_NAME | SERVICE_ID | START_AT            | STATUS
1  | Ana Souza   | 1          | 2027-03-10 10:00:00 | CONFIRMED
2  | Bruno Lima  | 1          | 2027-03-10 14:00:00 | CANCELLED
3  | Caio Rocha  | 2          | 2027-03-10 16:00:00 | CONFIRMED   (Barba, 30 min)
```

## RF01 - serviços

$ curl -s 'http://localhost:18080/services'
```json
[{"id":1,"name":"Corte de cabelo","description":"Corte masculino ou feminino","price":50.00,"durationMinutes":60},{"id":2,"name":"Barba","description":"Barba com toalha quente","price":30.00,"durationMinutes":30},{"id":3,"name":"Manicure","description":"Cutilagem e esmaltação","price":40.00,"durationMinutes":60},{"id":4,"name":"Coloração","description":"Coloração completa","price":150.00,"durationMinutes":120}]
(HTTP 200)
```

## RF03 - agendamentos

$ curl -s 'http://localhost:18080/appointments'
```json
[{"id":1,"clientName":"Ana Souza","clientContact":"ana@email.com","serviceId":1,"startAt":"2027-03-10T10:00","endAt":"2027-03-10T11:00","status":"CONFIRMED","createdAt":"2026-12-04T21:00","cancelledAt":null},{"id":2,"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CANCELLED","createdAt":"2026-12-04T21:01","cancelledAt":"2026-12-04T21:05"},{"id":3,"clientName":"Caio Rocha","clientContact":"caio@email.com","serviceId":2,"startAt":"2027-03-10T16:00","endAt":"2027-03-10T16:30","status":"CONFIRMED","createdAt":"2026-12-04T21:02","cancelledAt":null}]
(HTTP 200)
```

$ curl -s 'http://localhost:18080/appointments/2'
```json
{"id":2,"clientName":"Bruno Lima","clientContact":"(31) 99999-0000","serviceId":1,"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00","status":"CANCELLED","createdAt":"2026-12-04T21:01","cancelledAt":"2026-12-04T21:05"}
(HTTP 200)
```

$ curl -s 'http://localhost:18080/appointments/999'
```json
{"code":"APPOINTMENT_NOT_FOUND","message":"Agendamento 999 não encontrado"}
(HTTP 404)
```

## RF05 - disponibilidade

Corte de cabelo (60 min) em 2027-03-10: o agendamento ativo das 10:00 tira 09:30, 10:00 e 10:30; o cancelado das 14:00 **não** ocupa (RN06); a Barba das 16:00–16:30 (outro serviço, agenda única) tira 15:30 e 16:00. Resultado: 19 candidatos - 5 = 14 horários.

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=1&date=2027-03-10'
```json
{"serviceId":1,"date":"2027-03-10","durationMinutes":60,"slots":[{"startAt":"2027-03-10T08:00","endAt":"2027-03-10T09:00"},{"startAt":"2027-03-10T08:30","endAt":"2027-03-10T09:30"},{"startAt":"2027-03-10T09:00","endAt":"2027-03-10T10:00"},{"startAt":"2027-03-10T11:00","endAt":"2027-03-10T12:00"},{"startAt":"2027-03-10T11:30","endAt":"2027-03-10T12:30"},{"startAt":"2027-03-10T12:00","endAt":"2027-03-10T13:00"},{"startAt":"2027-03-10T12:30","endAt":"2027-03-10T13:30"},{"startAt":"2027-03-10T13:00","endAt":"2027-03-10T14:00"},{"startAt":"2027-03-10T13:30","endAt":"2027-03-10T14:30"},{"startAt":"2027-03-10T14:00","endAt":"2027-03-10T15:00"},{"startAt":"2027-03-10T14:30","endAt":"2027-03-10T15:30"},{"startAt":"2027-03-10T15:00","endAt":"2027-03-10T16:00"},{"startAt":"2027-03-10T16:30","endAt":"2027-03-10T17:30"},{"startAt":"2027-03-10T17:00","endAt":"2027-03-10T18:00"}]}
(HTTP 200)
```

Coloração (120 min), mesma data: somem os candidatos que cruzam 10:00–11:00 (08:30 a 10:30) e 16:00–16:30 (14:30 a 16:00). Sem agendamentos o último início seria 16:00; aqui o último livre é 14:00 (8 horários).

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=4&date=2027-03-10'
```json
{"serviceId":4,"date":"2027-03-10","durationMinutes":120,"slots":[{"startAt":"2027-03-10T08:00","endAt":"2027-03-10T10:00"},{"startAt":"2027-03-10T11:00","endAt":"2027-03-10T13:00"},{"startAt":"2027-03-10T11:30","endAt":"2027-03-10T13:30"},{"startAt":"2027-03-10T12:00","endAt":"2027-03-10T14:00"},{"startAt":"2027-03-10T12:30","endAt":"2027-03-10T14:30"},{"startAt":"2027-03-10T13:00","endAt":"2027-03-10T15:00"},{"startAt":"2027-03-10T13:30","endAt":"2027-03-10T15:30"},{"startAt":"2027-03-10T14:00","endAt":"2027-03-10T16:00"}]}
(HTTP 200)
```

## Erros (formato {code, message}, nenhum 500)

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=1&date=2020-01-01'
```json
{"code":"PAST_DATE","message":"Data no passado: 2020-01-01"}
(HTTP 400)
```

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=99&date=2027-03-10'
```json
{"code":"SERVICE_NOT_FOUND","message":"Serviço 99 não encontrado"}
(HTTP 404)
```

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=1'
```json
{"code":"VALIDATION_ERROR","message":"Parâmetro obrigatório ausente: date"}
(HTTP 400)
```

$ curl -s 'http://localhost:18080/appointments/availability?serviceId=1&date=10/03/2027'
```json
{"code":"VALIDATION_ERROR","message":"Valor inválido para 'date': 10/03/2027"}
(HTTP 400)
```

$ curl -s 'http://localhost:18080/appointments/abc'
```json
{"code":"VALIDATION_ERROR","message":"Valor inválido para 'id': abc"}
(HTTP 400)
```

$ curl -s 'http://localhost:18080/appointments/1/detalhes'
```json
{"code":"ROUTE_NOT_FOUND","message":"Rota não encontrada: /appointments/1/detalhes"}
(HTTP 404)
```

$ curl -s -X DELETE 'http://localhost:18080/appointments/1'
```json
{"code":"METHOD_NOT_ALLOWED","message":"Método DELETE não suportado nesta rota"}
(HTTP 405)
```

## Swagger

$ curl -s -o /dev/null -w '%{http_code}' http://localhost:18080/swagger-ui/index.html
```text
200
```

Rotas e respostas documentadas no OpenAPI (`/v3/api-docs`):
```text
GET    /services                      respostas=200,503  com exemplo=2
GET    /appointments                  respostas=200,503  com exemplo=2
GET    /appointments/{id}             respostas=200,400,404,503  com exemplo=4
GET    /appointments/availability     respostas=200,400,404,503  com exemplo=4
```
