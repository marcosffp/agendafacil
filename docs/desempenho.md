# Teste de desempenho (Macro 7)

> Estado: **versão congelada no M6; medições ainda não feitas (M7).** Este documento recebe o método, os resultados, a comparação, as limitações e as melhorias no M7.

## Versão medida

| Item | Valor |
| --- | --- |
| Tag | `v1.0` |
| Commit | `cd900cd7ac5a15d5d8587ba9e189c920eafddf87` (merge do PR #7) |
| Data do congelamento | 2026-12-07 |
| Validação | clone limpo do GitHub, seguindo só o README: 173 testes passando no Docker; aplicação no perfil padrão e no perfil `carga` ([evidencias/congelamento/](../evidencias/congelamento/)) |

Toda medição do M7 parte de um clone da tag:

```bash
git clone https://github.com/marcosffp/agendafacil.git
cd agendafacil
git checkout v1.0
git rev-parse HEAD     # deve mostrar cd900cd7ac5a15d5d8587ba9e189c920eafddf87
```

Regra do plano: depois da tag, só entram correções de defeito. Uma correção gera uma nova tag (`v1.0.1`) e obriga a repetir as medições e regravar os trechos de vídeo afetados.

## Massa de dados

Gerada pelo perfil `carga` ([`GeradorDeMassa`](../src/main/java/com/agendafacil/carga/GeradorDeMassa.java), [`CargaDeMassa`](../src/main/java/com/agendafacil/carga/CargaDeMassa.java)), que já faz parte da `v1.0`:

| Item | Valor |
| --- | --- |
| Período | 63 dias seguidos a partir de 2027-03-01 (até 2027-05-02) |
| Por dia | 8 `CONFIRMED` (08, 09, 10, 11, 13, 14, 15 e 16 h) e 1 criado às 12:00 e cancelado |
| Total | 567 registros: 504 `CONFIRMED` e 63 `CANCELLED` |
| Horários livres por dia | 2: 12:00 (liberado pelo cancelamento) e 17:00 |
| Zerar o banco | o perfil usa `ddl-auto=create`: cada subida recria as tabelas e gera a massa de novo |
| Sinal de pronto | linha `MASSA PRONTA: 567 registros` no log |

Endpoint dos dois experimentos: `GET /appointments/availability?serviceId=1&date=2027-03-10`. Com a massa, a resposta tem exatamente 2 horários (12:00 e 17:00). Evidência: [evidencias/desempenho/m6-massa.md](../evidencias/desempenho/m6-massa.md).

Atenção às datas: a RN03 impede criar agendamentos no passado, e o perfil `carga` se recusa a subir se `agendafacil.massa.inicio` não estiver no futuro. Medições feitas a partir de 2027-03-01 exigem avançar o início da massa e a data consultada (isso seria uma mudança de configuração depois da tag e precisaria ser registrada aqui).

## Experimentos (a fazer no M7)

| Métrica | Campo no k6 | A (10 VUs, 1 min) | B (30 VUs, 1 min) | Variação |
| --- | --- | --- | --- | --- |
| Tempo médio (ms) | `http_req_duration` avg | a medir | a medir | a calcular |
| p95 (ms) | `http_req_duration` p(95) | a medir | a medir | a calcular |
| Requisições por segundo | `http_reqs` rate | a medir | a medir | a calcular |
| Taxa de erros (%) | `http_req_failed` rate × 100 | a medir | a medir | a calcular |
