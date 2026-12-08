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

Regra do plano: depois da tag, só entram correções de defeito, e uma correção que mude a aplicação gera uma nova tag e obriga a conferir o desempenho de novo e a regravar os trechos de vídeo afetados. A `v1.1` e a `v1.2` não mudaram a aplicação (só testes, documentação, evidências e o script k6); a `v1.2.1` é a primeira correção de defeito.

### Versão final (entrega e gravação): `v1.2.1`

A `v1.2.1` é a versão final (antes dela, a `v1.2`, commit `878f415`, e a `v1.1`, commit `eb1706e`). Ela corrige um defeito de entrada na criação: uma data inexistente no corpo do `POST /appointments` (`2027-02-29`) era ajustada para outro dia e gravada com 201. A correção muda a leitura do corpo do `POST`, o tratador de erros (503 também para `CannotCreateTransactionException`) e detalhes sem efeito em execução (documentação do Swagger, comentários, código que não era usado):

```bash
git diff --stat v1.0 v1.2.1 -- src/main pom.xml Dockerfile docker-compose.yml
```

O endpoint medido (`GET /appointments/availability`) não tem corpo e não passa por nenhum dos trechos alterados. Para conferir na prática, a `v1.0` e a `v1.2.1` foram medidas **alternadas, na mesma sessão e nas mesmas condições**, com o mesmo `carga.js` e o mesmo roteiro de cada rodada (container recriado, massa gerada, aquecimento de 30 s descartado): 2 rodadas de A e 2 de B para cada versão, na ordem v1.0-A, v1.2.1-A, v1.0-B, v1.2.1-B, v1.2.1-A, v1.0-A, v1.2.1-B, v1.0-B. Média das 2 rodadas:

| Métrica | A `v1.0` | A `v1.2.1` | B `v1.0` | B `v1.2.1` |
| --- | --- | --- | --- | --- |
| Tempo médio (ms) | 1,71 (1,65 · 1,78) | 1,79 (1,80 · 1,79) | 1,81 (1,80 · 1,82) | 1,79 (1,81 · 1,78) |
| p95 (ms) | 2,82 (2,69 · 2,96) | 2,98 (3,03 · 2,93) | 3,15 (3,23 · 3,06) | 3,15 (3,23 · 3,06) |
| Requisições por segundo | 97,36 | 97,27 | 291,78 | 291,84 |
| Taxa de erros | 0% | 0% | 0% | 0% |

As duas versões ficam dentro da variação entre rodadas da mesma versão: em B são praticamente iguais, e em A a diferença (0,08 ms na média) é menor que a diferença entre as duas rodadas da própria `v1.0` (0,13 ms). Não há diferença mensurável causada pela correção, e as conclusões da análise valem para a `v1.2.1`. Por isso as medições oficiais continuam sendo as 6 rodadas da `v1.0` descritas abaixo.

Nessa sessão de confirmação, os valores absolutos das **duas** versões ficaram mais altos que os do M7 (tempo médio de ~1,7 a 1,8 ms contra 1,41 a 1,43 ms; p95 de ~2,8 a 3,2 ms contra 2,01 a 2,33 ms), com o RPS praticamente igual. Como a `v1.0` subiu tanto quanto a `v1.2.1`, a causa é o estado da máquina naquele momento (outra hora do dia, outros programas abertos), e não o código. Isso reforça a limitação de rodar tudo na mesma máquina e mostra por que só se comparam números medidos na mesma sessão. Saída das 8 rodadas: [evidencias/desempenho/confirmacao-v1.2.1.log](../evidencias/desempenho/confirmacao-v1.2.1.log); arquivos: `desempenho/resultados/confirmacao-*.json`.

O que mudou depois da `v1.0` no que diz respeito a este documento: o script `desempenho/carga.js` (escrito no M7, commit `149966b`, e usado nas 6 rodadas) ganhou `thresholds` na `v1.1` (seção [SLO de referência](#slo-de-referência-e-critério-de-aceitação)). Os `thresholds` só definem o critério de aprovação do teste; VUs, duração, pausa, endpoint e checks continuam iguais.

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

![Massa do perfil carga: MASSA PRONTA com 567 registros e 2 horários livres em 2027-03-10](../evidencias/desempenho/prints/08-massa-perfil-carga.png)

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
| Verificações (`check`) | status 200, corpo com a lista `slots` e exatamente 2 horários livres (o check conta os horários, sem conferir quais são; na massa, os 2 livres de 2027-03-10 são 12:00 e 17:00, conferidos no M6); o `setup()` aborta se a API não responder ou se houver menos de 567 agendamentos |
| Uso de CPU e memória | `docker stats --no-stream` a cada ~9 s durante cada experimento ([evidencias/desempenho/docker-stats/](../evidencias/desempenho/docker-stats/)) |
| Datas | medição em 2026-12-07, antes de 2027-03-01: a massa e a data consultada são as da `v1.0`, sem mudança de configuração |

Ambiente (a mesma máquina para tudo, sem outros programas pesados abertos):

| Item | Valor |
| --- | --- |
| CPU | Intel Core i7-13620H (10 núcleos, 16 threads) |
| Memória | 23,7 GB (12 GB disponíveis para a VM do Docker) |
| Sistema | Windows 11 Home 10.0.26200, Docker Engine 29.3.1 no Docker Desktop (WSL2, kernel 6.6.87.2), 16 CPUs na VM |
| Aplicação | `v1.0` (`cd900cd`), imagem `eclipse-temurin:21.0.13_9-jre-noble`, Spring Boot 4.1.3, H2 em arquivo, perfil `carga`, configuração padrão de Tomcat e HikariCP |
| k6 | container `grafana/k6:2.3.0` na mesma máquina e na mesma rede do Compose (`http://app:8080`) |

Para repetir, seguir o [README](../README.md#teste-de-desempenho-m7). O roteiro exato usado está em [evidencias/desempenho/README.md](../evidencias/desempenho/README.md).

## Tipo de teste e modelo de carga

O termo guarda-chuva *performance testing* se divide em três tipos: **carga** (*load*: carga esperada, de normal a pico, duração curta ou média, para validar SLAs), **estresse** (*stress*: além do pico, até a ruptura) e **resistência** (*soak*: carga média ou alta por horas, para achar vazamentos).

Os experimentos A e B são **testes de carga**:

- A carga é a esperada para um pequeno negócio com agenda única, e não uma carga extrema: 10 (A) e 30 (B) usuários virtuais simultâneos, fixos durante 1 minuto, como o enunciado define.
- A pergunta é a do teste de carga ("como a aplicação se comporta com essa quantidade de usuários?"), e não a do estresse ("onde ela quebra e como se recupera?"). Por isso a aplicação não foi levada à falha.
- Também não são teste de resistência: 1 minuto não detecta vazamento de memória nem degradação lenta, que exigem horas.

**Pausa de 0,1 s (*think time*).** Cada usuário virtual faz uma requisição e espera 0,1 s antes da próxima (`sleep(0.1)`). A pausa representa o intervalo de um usuário entre uma ação e outra. Sem ela, cada VU dispararia requisições sem parar, o que mede a vazão máxima de 10 ou 30 conexões em laço, ou seja, já é um ensaio de estresse. O efeito colateral, assumido e analisado abaixo, é que o RPS fica limitado pelo script: cada VU faz no máximo ≈ 1 ÷ 0,1023 s ≈ 9,8 requisições por segundo.

**Sem *ramp-up* nem *ramp-down*.** O teste de carga típico tem subida, platô (*steady state*, onde se mede) e descida. O enunciado, porém, define cada experimento como uma quantidade **fixa** de usuários simultâneos por 1 minuto. Por isso os VUs começam e terminam juntos (`vus` + `duration`), e o minuto inteiro é o platô. A função de estabilização que a subida teria é feita pelo **aquecimento**: 30 s com 10 VUs antes de cada rodada, descartados, depois de a JVM ser recriada. Ele tira da medição a compilação JIT e o primeiro acesso aos dados.

**Estresse fica como próximo passo, não como substituto.** Encontrar o limite (aumento progressivo de VUs com `ramping-vus`, sem pausa) responderia a outra pergunta. Os experimentos A e B são os exigidos pelo enunciado e continuam sendo a base da comparação (melhoria 5).

## Resultados

![Comparativo A × B: mediana das 3 rodadas de cada experimento](../evidencias/desempenho/prints/07-comparativo-A-B.png)

Mediana das 3 rodadas (valores de cada rodada entre parênteses, na ordem 1, 2, 3). Os valores vêm de [`desempenho/resultados/*-resumo.json`](../desempenho/resultados/), arredondados a 2 casas; a variação é calculada com os valores completos dos JSON (por isso 1,43 ÷ 1,41 dá +1,4% com os números exibidos, mas +1,5% com os completos: 1,4291 ÷ 1,4082).

| Métrica | Campo no k6 | A (10 VUs, 1 min) | B (30 VUs, 1 min) | Variação |
| --- | --- | --- | --- | --- |
| Tempo médio (ms) | `http_req_duration` avg | **1,41** (1,42 · 1,41 · 1,40) | **1,43** (1,43 · 1,45 · 1,42) | +1,5% |
| p95 (ms) | `http_req_duration` p(95) | **2,01** (2,04 · 2,01 · 1,96) | **2,33** (2,28 · 2,34 · 2,33) | +16,1% |
| Requisições por segundo | `http_reqs` rate | **97,73** (97,71 · 97,75 · 97,73) | **293,15** (293,15 · 293,13 · 293,31) | +200,0% (×3,00) |
| Taxa de erros (%) | `http_req_failed` rate × 100 | **0** (0 · 0 · 0) | **0** (0 · 0 · 0) | — |

Resumo do k6 de cada rodada (saída do terminal registrada em [m7-terminal.log](../evidencias/desempenho/m7-terminal.log); os PNG são renderizados a partir desse log por [`gerar-prints.mjs`](../evidencias/desempenho/gerar-prints.mjs), não são capturas de tela).

**Diferença de 0,01 ms entre os prints e a tabela.** O resumo de texto do k6 **trunca** os valores, enquanto a tabela **arredonda** os valores completos dos JSON. Por isso o print pode mostrar 0,01 ms a menos: em B1, o JSON tem tempo médio 1,4291 ms e p95 2,2774 ms; o terminal mostra `avg=1.42ms` e `p(95)=2.27ms`, e a tabela, 1,43 e 2,28. A fonte dos números da tabela são os JSON.

| Rodada | A (10 VUs) | B (30 VUs) |
| --- | --- | --- |
| 1 | [01-A-rodada1.png](../evidencias/desempenho/prints/01-A-rodada1.png) | [02-B-rodada1.png](../evidencias/desempenho/prints/02-B-rodada1.png) |
| 2 | [03-A-rodada2.png](../evidencias/desempenho/prints/03-A-rodada2.png) | [04-B-rodada2.png](../evidencias/desempenho/prints/04-B-rodada2.png) |
| 3 | [05-A-rodada3.png](../evidencias/desempenho/prints/05-A-rodada3.png) | [06-B-rodada3.png](../evidencias/desempenho/prints/06-B-rodada3.png) |

![Resumo do k6, experimento B, rodada 1](../evidencias/desempenho/prints/02-B-rodada1.png)

Métricas auxiliares (mediana das 3 rodadas):

| Métrica | A | B |
| --- | --- | --- |
| Mediana do tempo (`med`, ms) | 1,37 | 1,28 |
| Tempo máximo (ms) | 5,6 (4,9 a 6,7) | 7,3 (7,0 a 14,3) |
| Requisições por rodada | 5.872 | 17.612 |
| Duração de uma iteração (`iteration_duration` avg, ms) | 102,3 | 102,3 |
| Checks aprovados | 100% (17.610 por rodada) | 100% (52.830 por rodada) |
| CPU da aplicação em regime (`docker stats`, 100% = 1 núcleo) | ~4% a 19% (uma amostra isolada de 36% em A1) | ~10% a 14% (9,7% a 14,0%; 40% a 45% na primeira amostra) |
| CPU do k6 | ~5% | ~10% |
| Memória da aplicação | ~490 a 550 MiB | ~500 a 600 MiB (495,9 a 603 MiB) |

![docker stats durante o experimento B, rodada 1](../evidencias/desempenho/prints/09-docker-stats-B-rodada1.png)

**O que as métricas contêm.** Os valores do k6 incluem, além das requisições ao endpoint medido, as **2 requisições do `setup()`** (`GET /services` e `GET /appointments`, que conferem se a API está no ar e se a massa está completa). Isso vale para **todas** as métricas da tabela, e não só para o RPS: `http_reqs` (contagem e taxa), `http_req_failed` e `http_req_duration` (médio, p95, mediana e máximo). São 2 de 5.872 requisições em A (0,03%) e 2 de 17.612 em B (0,01%). No tempo médio e no p95 o efeito é desprezível: 2 amostras não deslocam o percentil 95 de 5.872. No **tempo máximo**, não é possível dizer, com os arquivos guardados, se o maior valor de cada rodada veio do endpoint medido ou de uma das requisições do `setup()`, porque o k6 não separa as amostras por endpoint no resumo. Há só um indício indireto, pela duração das iterações (ver [Limitações](#limitações)). Por isso o máximo é só uma métrica auxiliar. Os resultados guardados não foram recalculados; uma nova medição só com o endpoint (requisições marcadas com uma tag e a submétrica correspondente) está nas melhorias.

As 6 rodadas ficaram muito próximas entre si (RPS com variação abaixo de 0,1%; p95 com amplitude de 0,08 ms em A e de 0,07 ms em B, ou seja, até 0,05 ms da mediana), o que dá confiança à mediana. Arquivos: [desempenho/resultados/](../desempenho/resultados/). Prints: [evidencias/desempenho/prints/](../evidencias/desempenho/prints/), com o comparativo em [07-comparativo-A-B.png](../evidencias/desempenho/prints/07-comparativo-A-B.png).

## SLO de referência e critério de aceitação

Conceitos:

- **SLI** (indicador): a métrica medida, por exemplo `http_req_duration` p95, taxa de erro ou percentual de disponibilidade;
- **SLO** (objetivo interno): a meta sobre o indicador. Dois exemplos usuais: "p95 < 200 ms" e "p95 < 2 s, taxa de erro < 1%, disponibilidade > 99,9%";
- **SLA** (contrato com o cliente, com penalidades).

O projeto **não tem** um SLO formal de produção, e o enunciado diz que não existe meta mínima de desempenho. Para que a análise tenha um critério de comparação, adotamos como **referência didática** o segundo exemplo, que inclui a taxa de erro (a disponibilidade não se aplica a um teste de 1 minuto). Não é um requisito do projeto:

| SLI | SLO de referência | A (mediana) | B (mediana) | Pior rodada | Atende? |
| --- | --- | --- | --- | --- | --- |
| p95 de `http_req_duration` | < 2.000 ms | 2,01 ms | 2,33 ms | 2,34 ms (B2) | Sim, nas 6 rodadas |
| Taxa de erros (`http_req_failed`) | < 1% | 0% | 0% | 0% | Sim, nas 6 rodadas |

A partir da `v1.1`, o script declara essa referência como `thresholds` do k6 (`p(95)<2000` e `rate<0.01`): o resumo mostra ✓ ou ✗ em cada critério, e o k6 termina com erro se algum falhar. Os `thresholds` não mudam a carga. As 6 rodadas foram executadas antes de eles existirem, e a tabela acima aplica o mesmo critério aos valores guardados. Validação do script com os `thresholds` (execução curta, de 10 s e sem aquecimento, feita **em outra máquina (macOS)**, e não na máquina das medições, só para conferir a sintaxe e a avaliação do critério; **não é medição** e não entra na análise; saída em [k6-validacao-thresholds.txt](../evidencias/desempenho/k6-validacao-thresholds.txt)):

![Validação dos thresholds no k6: ✓ http_req_duration e ✓ http_req_failed](../evidencias/desempenho/prints/10-k6-validacao-thresholds.png)

**O que isso demonstra:** com 10 e 30 usuários e esse perfil de carga, a aplicação fica cerca de três ordens de grandeza abaixo do limite de p95 de referência e sem erros; o p95 da pior rodada (2,34 ms) também fica muito abaixo do exemplo mais rigoroso, de 200 ms. **O que não demonstra:** que o SLO seria atendido com mais usuários, sem pausa, com mais dados ou noutra máquina; que o valor de 2 s é adequado ao negócio (é um exemplo didático, não uma meta negociada); nem algo sobre disponibilidade ao longo do tempo, que é o SLI típico de um SLA.

## Análise

As perguntas abaixo respondem aos itens de análise do enunciado: resultados e comparação de 10 × 30 usuários (seção [Resultados](#resultados) e primeira pergunta), aumento de tempo de resposta e de erros (segunda e terceira), limitações da aplicação com o aumento da carga (quarta) e melhorias (seção [Melhorias propostas](#melhorias-propostas)).

**O RPS cresceu perto de 3 vezes?** Sim, exatamente: 97,73 → 293,15 req/s (×3,00). No modelo fechado, cada VU completa uma iteração a cada 0,1 s de pausa + o tempo da requisição. Com iterações de 102,3 ms, o teto teórico é 10 ÷ 0,1023 = 97,8 req/s em A e 30 ÷ 0,1023 = 293,3 req/s em B, praticamente o que foi medido. Ou seja, a vazão foi ditada pela pausa dos usuários virtuais, e não pela aplicação: o servidor atendeu tudo o que foi pedido, sem fila visível. Não há sinal de saturação.

**Média e p95 se afastaram?** Pouco. A média quase não mudou (+1,5%) e a mediana até caiu (1,37 → 1,28 ms). O p95 subiu 16% (2,01 → 2,33 ms) e a distância entre média e p95 passou de 0,60 para 0,90 ms; o máximo também foi maior em B (até 14,3 ms numa rodada; há indício de que veio do endpoint medido, ver [Limitações](#limitações)). Isso mostra uma cauda um pouco mais pesada com 30 VUs. Uma explicação compatível, **não verificada** (não houve medição de filas, threads nem pausas da JVM), é que de vez em quando duas ou mais requisições chegam juntas e uma espera a outra. Em valores absolutos o efeito é de décimos de milissegundo, longe de formar fila. A mediana menor em B é compatível com a JVM mais "quente" (mais requisições compiladas pelo JIT e dados em cache) quando o tráfego é maior, mas essa explicação não foi verificada.

**Houve erros?** Não. Nenhuma requisição falhou nas 6 rodadas (`http_req_failed` = 0%) e todos os checks passaram, inclusive o que confere que a resposta traz exatamente 2 horários livres, a quantidade esperada pela massa (o check conta os horários; quais são, 12:00 e 17:00, foi conferido no M6). A aplicação respondeu certo sob carga, e não apenas rápido.

**A aplicação apresentou limitações com o aumento da carga? Qual o gargalo provável?** Não: de 10 para 30 usuários, a aplicação atendeu 3 vezes mais requisições sem erros e com tempo médio praticamente igual; só a cauda (p95) subiu, em 0,3 ms. Nenhum recurso chegou perto do limite nesse perfil de carga; o fator limitante foi a pausa do próprio script. As evidências:

- CPU da aplicação entre ~10% e 14% de **um** núcleo em B, numa VM com 16; o pico de 40% a 45% aparece só na primeira amostra, logo após o início, e cai em seguida (em A, a amostra isolada de 36% é a terceira da rodada A1).
- Pela lei de Little, a concorrência média dentro do servidor é RPS × tempo = 293 × 0,00143 s ≈ 0,4 requisição em B. O pool padrão do HikariCP (10 conexões) e o do Tomcat (200 threads) ficam praticamente ociosos.
- O k6 usou cerca de 10% de um núcleo em B: a disputa de CPU com a aplicação existiu, mas foi pequena.

O gargalo que aparece primeiro quando a carga ou os dados crescerem é a consulta de conflitos (`AppointmentRepository.findAtivosQueSobrepoem`). A tabela `appointments` não tem índice em `start_at` nem em `status` (a entidade só declara a chave primária), então o esperado é que cada chamada varra a tabela inteira. Isso **não foi verificado** com `EXPLAIN` no H2. Com 567 linhas isso custa pouco, mas o custo cresce com o número de agendamentos, e não com o número de agendamentos do dia consultado.

## Limitações

- O k6 e a aplicação rodam na mesma máquina (e na mesma VM do Docker) e disputam CPU. Aqui o efeito foi pequeno (k6 com ~10% de um núcleo), mas pode inflar os tempos de B.
- O modelo é fechado, com pausa fixa de 0,1 s: o RPS é limitado pela pausa, e por isso **os experimentos não encontram a capacidade máxima da aplicação**. As conclusões valem para esse perfil de carga, essa massa (567 registros) e essa máquina.
- A distância entre A e B é pequena para estressar o sistema: com 30 VUs a aplicação ainda estava folgada.
- As duas requisições do `setup()` (outros endpoints) entram em **todas** as métricas: contagem e taxa de requisições, taxa de erros e tempos (médio, p95, mediana, máximo). A distorção é desprezível no médio, no p95 e no RPS (2 de 5.872 em A, 0,03%; 2 de 17.612 em B, 0,01%), mas impede atribuir o tempo máximo ao endpoint com certeza. A taxa (`rate`) também é calculada sobre o tempo total do teste, incluindo o `setup()` e o encerramento.
- `docker stats` dá uma amostra pontual a cada ~9 s (5 a 6 por experimento), suficiente para mostrar a ordem de grandeza, mas não picos curtos.
- Docker Desktop no Windows (WSL2) acrescenta uma camada de virtualização; em Linux nativo os números absolutos podem ser diferentes.
- O script `carga.js` foi escrito depois da tag. Ele não muda a aplicação: a aplicação medida é a `v1.0` (`cd900cd`), construída a partir do clone limpo.
- Tempo máximo isolado de 14,3 ms em B2 (1 requisição em 17.612). A causa **não foi verificada** (uma pausa da JVM, como coleta de lixo, ou do sistema). Há um indício de que veio do endpoint medido, e não do `setup()`: a iteração mais longa de B2 durou 115,1 ms (`iteration_duration` max), o que corresponde a 100 ms de pausa + uma requisição de ~14 ms; nas outras rodadas a iteração mais longa ficou entre 105,8 e 108,5 ms. As requisições do `setup()` não fazem parte de nenhuma iteração. Não altera a média nem o p95.
- O aquecimento não tem saída guardada (só o marcador no log), e as amostras de `docker stats` não registram o horário de cada uma: o intervalo de ~9 s vem do roteiro usado, e não de um carimbo de tempo.
- O SLO usado na análise é uma referência didática, e não um requisito do projeto.

## Melhorias propostas

1. **Índice em `appointments (start_at)` e um limite inferior na consulta.** A consulta filtra `start_at < :fim and end_at > :inicio and status <> :cancelado`. Um índice só em `start_at` limita apenas um lado (tudo o que começa antes do fim do período), então sozinho ainda leria os dias anteriores. Como nenhum agendamento atravessa o dia (expediente das 08:00 às 18:00), a consulta pode ganhar a condição `start_at >= :inicioDoDia`, que não muda o resultado; com ela, o índice em `start_at` localiza só as linhas do dia, e o filtro de status é aplicado nessas poucas linhas. Pôr `status` na primeira coluna não ajudaria, porque a condição sobre ele é uma desigualdade (`<>`). Assim o tempo fica estável quando a massa crescer (conferir com `EXPLAIN`). O filtro por período e status já é feito no banco (JPQL); faltam o índice e o limite inferior.
2. **Cache da disponibilidade por (serviço, data)**, invalidado na criação e no cancelamento de agendamentos daquele dia. A rota é muito mais lida do que escrita; o cuidado é invalidar corretamente para não oferecer um horário já ocupado (RN04).
3. **Ajuste do pool de conexões (HikariCP)** só se um teste mais pesado mostrar espera por conexão. Nas medições, a concorrência média foi de ~0,4 requisição, longe das 10 conexões padrão.
4. **PostgreSQL no lugar do H2 em arquivo** para um ambiente real: concorrência de escrita melhor, plano de execução visível (`EXPLAIN`) e índices mais previsíveis.
5. **Próximo experimento: teste de estresse para medir a capacidade.** Rodar sem pausa (ou com VUs crescentes por etapas, `ramping-vus`) até o RPS parar de crescer e o p95 subir, de preferência com o k6 em outra máquina. Só assim aparece o ponto de saturação que estes dois testes de carga não alcançaram. É um experimento adicional: não substitui A e B.
6. **Medir só o endpoint.** Marcar a requisição do endpoint com uma tag (ex.: `tags: { name: 'availability' }`) e reportar a submétrica `http_req_duration{name:availability}`, separando-a das requisições do `setup()`. Exige repetir as 6 rodadas, sem misturar com os resultados atuais.
