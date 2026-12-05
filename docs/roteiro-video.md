# Roteiro do vídeo

A gravação acontece só no M8, a partir da tag `v1.0`. Cada macro acrescenta aqui o roteiro do seu trecho.

## Apresentação (1 min) - escrito no M1

1. Contexto: AgendaFácil, API REST de agendamento de serviços (pequenos negócios).
2. Funcionalidades escolhidas: RF01 a RF05 e RN01 a RN07.
3. Tecnologias: Java 21, Spring Boot 4.1.3, H2, JUnit 6, Cucumber 8.1, Mockito, springdoc 3.1, k6 2.3, Docker.
4. Estrutura: mostrar a árvore do repositório (`src/main`, `src/test`, `docs/`, `evidencias/`, `desempenho/`).
5. Banco: H2 em arquivo dentro do volume Docker `agendafacil-data`; mostrar rapidamente que os dados sobrevivem a `docker compose down` + `up`.
6. Subida: `docker compose up -d --build app` e abrir `http://localhost:8080/swagger-ui.html`.

## Consultas (45 s) - escrito no M2

Pré-condição: aplicação no ar e alguns agendamentos criados pelo POST (M3), incluindo um cancelado, em 2027-03-10.

1. Swagger, `GET /services`: mostrar nome, descrição, preço com duas casas e duração (RF01).
2. `GET /appointments`: lista com um `CONFIRMED` e um `CANCELLED` (com `cancelledAt`); `GET /appointments/{id}` de um deles (RF03).
3. `GET /appointments/availability?serviceId=1&date=2027-03-10` (RF05): apontar que o horário ocupado e os vizinhos que se sobrepõem somem, que os encostados (09:00 e 11:00) continuam, e que o horário do cancelado aparece (RN06).
4. Um erro rápido: `date=2020-01-01` → 400 `PAST_DATE` no formato `{code, message}`.
