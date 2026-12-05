# Evidência M1 - persistência e pilha (2026-12-04 21:41 -0300)

## 1ª subida
app-1  | 2026-12-04T21:41:12.419-03:00  INFO 1 --- [agendafacil] [           main] com.agendafacil.AgendaFacilApplication   : Started AgendaFacilApplication in 3.424 seconds (process running for 3.748)
app-1  | 2026-12-04T21:41:12.493-03:00  INFO 1 --- [agendafacil] [           main] c.a.config.CargaInicialDeServicos        : Carga inicial: 4 serviços cadastrados.

$ curl -s localhost:8080/services
[{"id":1,"name":"Corte de cabelo","description":"Corte masculino ou feminino","price":50.00,"durationMinutes":60},{"id":2,"name":"Barba","description":"Barba com toalha quente","price":30.00,"durationMinutes":30},{"id":3,"name":"Manicure","description":"Cutilagem e esmaltação","price":40.00,"durationMinutes":60},{"id":4,"name":"Coloração","description":"Coloração completa","price":150.00,"durationMinutes":120}]

$ curl -s -o /dev/null -w "%{http_code}" localhost:8080/swagger-ui/index.html
200
$ curl -s localhost:8080/v3/api-docs | head -c 200
{"openapi":"3.1.0","info":{"title":"AgendaFácil API","description":"Agendamento de serviços. Contrato completo em docs/contrato.md.","version":"1.0"},"servers":[{"url":"http://localhost:8080","descr

$ curl -s localhost:8080/nao-existe
{"code":"ROUTE_NOT_FOUND","message":"Rota não encontrada: /nao-existe"} (HTTP 404)

## Reinício (docker compose restart app)
app-1  | 2026-12-04T21:41:12.419-03:00  INFO 1 --- [agendafacil] [           main] com.agendafacil.AgendaFacilApplication   : Started AgendaFacilApplication in 3.424 seconds (process running for 3.748)
app-1  | 2026-12-04T21:41:27.499-03:00  INFO 1 --- [agendafacil] [           main] com.agendafacil.AgendaFacilApplication   : Started AgendaFacilApplication in 3.129 seconds (process running for 3.427)
app-1  | 2026-12-04T21:41:27.549-03:00  INFO 1 --- [agendafacil] [           main] c.a.config.CargaInicialDeServicos        : Serviços já cadastrados (4); carga inicial ignorada.

$ curl -s localhost:8080/services
[{"id":1,"name":"Corte de cabelo","description":"Corte masculino ou feminino","price":50.00,"durationMinutes":60},{"id":2,"name":"Barba","description":"Barba com toalha quente","price":30.00,"durationMinutes":30},{"id":3,"name":"Manicure","description":"Cutilagem e esmaltação","price":40.00,"durationMinutes":60},{"id":4,"name":"Coloração","description":"Coloração completa","price":150.00,"durationMinutes":120}]

## Container destruído e recriado (docker compose down && docker compose up -d app) - volume preservado
app-1  | 2026-12-04T21:41:40.895-03:00  INFO 1 --- [agendafacil] [           main] c.a.config.CargaInicialDeServicos        : Serviços já cadastrados (4); carga inicial ignorada.
$ curl -s localhost:8080/services | contagem
4
