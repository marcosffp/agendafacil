# Massa dos testes de desempenho (perfil `carga`)

Gerador: [`GeradorDeMassa`](../../src/main/java/com/agendafacil/carga/GeradorDeMassa.java), chamado no perfil `carga` por [`CargaDeMassa`](../../src/main/java/com/agendafacil/carga/CargaDeMassa.java). Configuração em [`application-carga.properties`](../../src/main/resources/application-carga.properties). Teste: [`GeradorDeMassaTest`](../../src/test/java/com/agendafacil/carga/GeradorDeMassaTest.java).

| Item | Valor |
| --- | --- |
| Período | 63 dias seguidos a partir de 2027-03-01 (até 2027-05-02) |
| Serviço | "Corte de cabelo", 60 min (id 1) |
| Por dia | 8 `CONFIRMED` (08, 09, 10, 11, 13, 14, 15 e 16 h) e 1 criado às 12:00 e cancelado |
| Total | 567 registros: 504 `CONFIRMED` e 63 `CANCELLED` |
| Livres por dia | 2: 12:00 (liberado pelo cancelamento, RN06) e 17:00 |
| Caminho | `ReservaDeHorario` (criação) e `CancelamentoDeAgendamento`: as mesmas regras da API, sem conflito possível |
| Zerar o banco | o perfil usa `ddl-auto=create`: cada subida recria as tabelas e gera a massa de novo |

Execução no Docker em 2026-12-07 (projeto Compose isolado `agendafacil-carga`, para não tocar no volume de dados do perfil padrão). As saídas abaixo são as registradas na execução; as **linhas de comando** (`$ ...`) foram normalizadas na `v1.2` para mostrar o `-p agendafacil-carga` por extenso. Os comandos originais não traziam o `-p`, mas o projeto isolado estava selecionado no ambiente: os nomes dos containers na saída (`agendafacil-carga-app-1`) mostram que foi ele o usado.

```text
$ SPRING_PROFILES_ACTIVE=carga docker compose -p agendafacil-carga up -d --build app
 Container agendafacil-carga-app-1 Started 
$ docker compose -p agendafacil-carga logs app | grep -E "Carga inicial|Gerando a massa|MASSA PRONTA"
07:01:43.831 c.a.config.CargaInicialDeServicos        : Carga inicial: 4 serviços cadastrados.
07:01:43.849 com.agendafacil.carga.CargaDeMassa       : Gerando a massa: 63 dias a partir de 2027-03-01, serviço Corte de cabelo (id 1)
07:01:44.641 com.agendafacil.carga.CargaDeMassa       : MASSA PRONTA: 567 registros (504 CONFIRMED, 63 CANCELLED) em 792 ms
$ curl -s localhost:8080/appointments  (contagem por status)
567 {'CONFIRMED': 504, 'CANCELLED': 63} 2027-03-01T08:00 2027-05-02T16:00
$ curl -s "localhost:8080/appointments/availability?serviceId=1&date=2027-03-10"
{"serviceId":1,"date":"2027-03-10","durationMinutes":60,"slots":[{"startAt":"2027-03-10T12:00","endAt":"2027-03-10T13:00"},{"startAt":"2027-03-10T17:00","endAt":"2027-03-10T18:00"}]}
$ SPRING_PROFILES_ACTIVE=carga docker compose -p agendafacil-carga restart app   (zera e gera de novo)
 Container agendafacil-carga-app-1 Started 
07:01:44.641 com.agendafacil.carga.CargaDeMassa       : MASSA PRONTA: 567 registros (504 CONFIRMED, 63 CANCELLED) em 792 ms
07:01:51.499 com.agendafacil.carga.CargaDeMassa       : MASSA PRONTA: 567 registros (504 CONFIRMED, 63 CANCELLED) em 781 ms
registros depois do reinício: 567
```

![Massa do perfil carga](prints/08-massa-perfil-carga.png)

O reinício confirma que o banco é zerado: depois dele continuam existindo 567 registros, e não 1.134.
