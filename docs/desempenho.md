# Teste de desempenho (Macro 7)

> Estado: **M7 concluído.** 3 rodadas de cada experimento, executadas em 2026-12-07 a partir de um clone limpo da `v1.0`. Evidências em [evidencias/desempenho/](../evidencias/desempenho/).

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

## Método

| Item | Valor |
| --- | --- |
| Endpoint | `GET /appointments/availability?serviceId=1&date=2027-03-10` (só leitura: os experimentos não alteram o banco) |
| Script | [`desempenho/carga.js`](../desempenho/carga.js) (k6 2.3.0, imagem `grafana/k6:2.3.0`) |
| Modelo de carga | fechado: VUs fixos, cada um faz 1 requisição e pausa 0,1 s (`sleep(0.1)`) |
| Experimento A | 10 VUs por 1 minuto |
| Experimento B | 30 VUs por 1 minuto |
| Rodadas | 3 de cada, alternando A1, B1, A2, B2, A3, B3; reporta-se a mediana de cada métrica |
| Antes de cada rodada | container da aplicação removido e recriado (JVM nova, banco zerado, massa gerada de novo), espera da linha `MASSA PRONTA: 567 registros` e aquecimento de 30 s com 10 VUs, descartado (JIT do Java) |
| Verificações (`check`) | status 200, corpo com a lista `slots` e exatamente 2 horários livres (12:00 e 17:00); o `setup()` aborta se a API não responder ou se houver menos de 567 agendamentos |
| Uso de CPU e memória | `docker stats --no-stream` a cada ~9 s durante cada experimento ([evidencias/desempenho/docker-stats/](../evidencias/desempenho/docker-stats/)) |
| Datas | medição em 2026-12-07, antes de 2027-03-01: a massa e a data consultada são as da `v1.0`, sem mudança de configuração |

Ambiente (a mesma máquina para tudo, sem outros programas pesados abertos):

| Item | Valor |
| --- | --- |
| CPU | Intel Core i7-13620H (10 núcleos, 16 threads) |
| Memória | 23,7 GB (12 GB disponíveis para a VM do Docker) |
| Sistema | Windows 11 Home 10.0.26200, Docker Desktop 29.3.1 (WSL2, kernel 6.6.87.2), 16 CPUs na VM |
| Aplicação | `v1.0` (`cd900cd`), imagem `eclipse-temurin:21.0.13_9-jre-noble`, Spring Boot 4.1.3, H2 em arquivo, perfil `carga`, configuração padrão de Tomcat e HikariCP |
| k6 | container `grafana/k6:2.3.0` na mesma máquina e na mesma rede do Compose (`http://app:8080`) |

Para repetir, seguir o [README](../README.md#teste-de-desempenho-m7). O roteiro exato usado está em [evidencias/desempenho/README.md](../evidencias/desempenho/README.md).

## Resultados

Mediana das 3 rodadas (valores de cada rodada entre parênteses, na ordem 1, 2, 3):

| Métrica | Campo no k6 | A (10 VUs, 1 min) | B (30 VUs, 1 min) | Variação |
| --- | --- | --- | --- | --- |
| Tempo médio (ms) | `http_req_duration` avg | **1,41** (1,42 · 1,41 · 1,40) | **1,43** (1,43 · 1,45 · 1,42) | +1,5% |
| p95 (ms) | `http_req_duration` p(95) | **2,01** (2,04 · 2,01 · 1,96) | **2,33** (2,28 · 2,34 · 2,33) | +16,1% |
| Requisições por segundo | `http_reqs` rate | **97,73** (97,71 · 97,75 · 97,73) | **293,15** (293,15 · 293,13 · 293,31) | +200,0% (×3,00) |
| Taxa de erros (%) | `http_req_failed` rate × 100 | **0** (0 · 0 · 0) | **0** (0 · 0 · 0) | — |

Métricas auxiliares (mediana das 3 rodadas):

| Métrica | A | B |
| --- | --- | --- |
| Mediana do tempo (`med`, ms) | 1,37 | 1,28 |
| Tempo máximo (ms) | 5,6 (4,9 a 6,7) | 7,3 (7,0 a 14,3) |
| Requisições por rodada | 5.872 | 17.612 |
| Duração de uma iteração (`iteration_duration` avg, ms) | 102,3 | 102,3 |
| Checks aprovados | 100% (17.610 por rodada) | 100% (52.830 por rodada) |
| CPU da aplicação em regime (`docker stats`, 100% = 1 núcleo) | 5% a 19% (uma amostra isolada de 36% em A1) | 10% a 14% (40% a 45% na primeira amostra) |
| CPU do k6 | ~5% | ~10% |
| Memória da aplicação | 490 a 550 MiB | 500 a 600 MiB |

As 6 rodadas ficaram muito próximas entre si (RPS com variação abaixo de 0,1%; p95 dentro de ±0,04 ms), o que dá confiança à mediana. Arquivos: [desempenho/resultados/](../desempenho/resultados/). Prints: [evidencias/desempenho/prints/](../evidencias/desempenho/prints/), com o comparativo em [07-comparativo-A-B.png](../evidencias/desempenho/prints/07-comparativo-A-B.png).

## Análise

**O RPS cresceu perto de 3 vezes?** Sim, exatamente: 97,73 → 293,15 req/s (×3,00). No modelo fechado, cada VU completa uma iteração a cada 0,1 s de pausa + o tempo da requisição. Com iterações de 102,3 ms, o teto teórico é 10 ÷ 0,1023 = 97,8 req/s em A e 30 ÷ 0,1023 = 293,3 req/s em B, praticamente o que foi medido. Ou seja, a vazão foi ditada pela pausa dos usuários virtuais, e não pela aplicação: o servidor atendeu tudo o que foi pedido, sem fila visível. Não há sinal de saturação.

**Média e p95 se afastaram?** Pouco. A média quase não mudou (+1,5%) e a mediana até caiu (1,37 → 1,28 ms). O p95 subiu 16% (2,01 → 2,33 ms) e a distância entre média e p95 passou de 0,60 para 0,90 ms; o máximo também foi maior em B (até 14,3 ms numa rodada). Isso mostra uma cauda um pouco mais pesada com 30 VUs: de vez em quando duas ou mais requisições chegam juntas e uma espera a outra (thread, conexão, coleta de lixo). Em valores absolutos o efeito é de décimos de milissegundo, longe de formar fila. A mediana menor em B é compatível com a JVM mais "quente" (mais requisições compiladas pelo JIT e dados em cache) quando o tráfego é maior, mas essa explicação não foi verificada.

**Houve erros?** Não. Nenhuma requisição falhou nas 6 rodadas (`http_req_failed` = 0%) e todos os checks passaram, inclusive o que confere que a resposta traz exatamente os 2 horários livres esperados. A aplicação respondeu certo sob carga, e não apenas rápido.

**Gargalo provável.** Nenhum recurso chegou perto do limite nesse perfil de carga; o fator limitante foi a pausa do próprio script. As evidências:

- CPU da aplicação entre 10% e 14% de **um** núcleo em B, numa VM com 16; o pico de 36% a 45% aparece só na primeira amostra, logo após o início, e cai em seguida.
- Pela lei de Little, a concorrência média dentro do servidor é RPS × tempo = 293 × 0,00143 s ≈ 0,4 requisição em B. O pool padrão do HikariCP (10 conexões) e o do Tomcat (200 threads) ficam praticamente ociosos.
- O k6 usou cerca de 10% de um núcleo em B: a disputa de CPU com a aplicação existiu, mas foi pequena.

O gargalo que aparece primeiro quando a carga ou os dados crescerem é a consulta de conflitos (`AppointmentRepository.findAtivosQueSobrepoem`). A tabela `appointments` não tem índice em `start_at` nem em `status`, então cada chamada varre a tabela inteira. Com 567 linhas isso custa pouco, mas o custo cresce com o número de agendamentos, e não com o número de agendamentos do dia consultado.

## Limitações

- O k6 e a aplicação rodam na mesma máquina (e na mesma VM do Docker) e disputam CPU. Aqui o efeito foi pequeno (k6 com ~10% de um núcleo), mas pode inflar os tempos de B.
- O modelo é fechado, com pausa fixa de 0,1 s: o RPS é limitado pela pausa, e por isso **os experimentos não encontram a capacidade máxima da aplicação**. As conclusões valem para esse perfil de carga, essa massa (567 registros) e essa máquina.
- A distância entre A e B é pequena para estressar o sistema: com 30 VUs a aplicação ainda estava folgada.
- As duas requisições do `setup()` entram em `http_reqs`, e a taxa é calculada sobre o tempo total do teste (incluindo o encerramento). A distorção é desprezível: 2 de 5.872 requisições (0,03%).
- `docker stats` dá uma amostra pontual a cada ~9 s (5 a 6 por experimento), suficiente para mostrar a ordem de grandeza, mas não picos curtos.
- Docker Desktop no Windows (WSL2) acrescenta uma camada de virtualização; em Linux nativo os números absolutos podem ser diferentes.
- O script `carga.js` foi escrito depois da tag. Ele não muda a aplicação: a aplicação medida é a `v1.0` (`cd900cd`), construída a partir do clone limpo.
- Tempo máximo isolado de 14,3 ms em B2 (1 requisição em 17.612): provavelmente uma pausa de coleta de lixo ou do sistema; não altera média nem p95.

## Melhorias propostas

1. **Índice em `appointments (status, start_at)`** (ou `(start_at, end_at)` com filtro de status). Faz a consulta de conflitos ler só o dia pedido, em vez da tabela toda, e mantém o tempo estável quando a massa crescer. O filtro por período e status já é feito no banco (JPQL), então falta só o índice.
2. **Cache da disponibilidade por (serviço, data)**, invalidado na criação e no cancelamento de agendamentos daquele dia. A rota é muito mais lida do que escrita; o cuidado é invalidar corretamente para não oferecer um horário já ocupado (RN04).
3. **Ajuste do pool de conexões (HikariCP)** só se um teste mais pesado mostrar espera por conexão. Nas medições, a concorrência média foi de ~0,4 requisição, longe das 10 conexões padrão.
4. **PostgreSQL no lugar do H2 em arquivo** para um ambiente real: concorrência de escrita melhor, plano de execução visível (`EXPLAIN`) e índices mais previsíveis.
5. **Próximo experimento: medir a capacidade.** Rodar sem pausa (ou com VUs crescentes por etapas, `ramping-vus`) até o RPS parar de crescer e o p95 subir, de preferência com o k6 em outra máquina. Só assim aparece o ponto de saturação que estes dois experimentos não alcançaram.
