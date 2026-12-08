# Evidências do teste de desempenho (M7)

Execução de 2026-12-07, das 08:25 às 08:36, a partir de um **clone limpo da tag `v1.0`** (`git rev-parse HEAD` = `cd900cd7ac5a15d5d8587ba9e189c920eafddf87`), com o script [`desempenho/carga.js`](../../desempenho/carga.js) copiado para o clone (o script é posterior à tag e não altera a aplicação). Método, resultados e análise: [docs/desempenho.md](../../docs/desempenho.md).

| Arquivo | Conteúdo |
| --- | --- |
| [m7-terminal.log](m7-terminal.log) | Saída das 6 rodadas, na ordem A1, B1, A2, B2, A3, B3: reinício da aplicação, linha `MASSA PRONTA`, aquecimento descartado e resumo do k6 (linhas de progresso removidas) |
| [docker-stats/](docker-stats/) | Uso de CPU e memória dos containers da aplicação e do k6, uma amostra a cada ~9 s durante cada experimento (`docker stats --no-stream`; 100% = 1 núcleo, a VM do Docker tem 16) |
| [prints/01 a 06](prints/) | Resumo do k6 de cada rodada, gerado a partir de `m7-terminal.log` |
| [prints/07-comparativo-A-B.png](prints/07-comparativo-A-B.png) | Mediana das 3 rodadas de cada experimento, valores por rodada e variação de A para B |
| [gerar-prints.mjs](gerar-prints.mjs) | Gera os prints **01 a 07** a partir dos arquivos (não chama a API): `node gerar-prints.mjs ../../desempenho/resultados m7-terminal.log prints` (precisa de `playwright-core` e do Chrome, como os prints do M2 e do M3) |
| [m6-massa.md](m6-massa.md) | Massa do perfil `carga` (M6) |
| [prints/08-massa-perfil-carga.png](prints/08-massa-perfil-carga.png) | Massa do perfil `carga`: `MASSA PRONTA: 567 registros` e 2 horários livres em 2027-03-10 (a partir de `m6-massa.md`) |
| [prints/09-docker-stats-B-rodada1.png](prints/09-docker-stats-B-rodada1.png) | CPU e memória durante o experimento B, rodada 1 (a partir de `docker-stats/B-rodada1-docker-stats.txt`) |
| [k6-validacao-thresholds.txt](k6-validacao-thresholds.txt) e [prints/10-k6-validacao-thresholds.png](prints/10-k6-validacao-thresholds.png) | Validação do `carga.js` com os `thresholds` da `v1.1` (10 s, sem aquecimento, macOS): ✓ nos dois critérios. **Não é medição** e não entra na análise |
| [confirmacao-v1.2.1.log](confirmacao-v1.2.1.log) | Confirmação depois da correção da `v1.2.1`: `v1.0` e `v1.2.1` medidas alternadas na mesma sessão, 2 rodadas de A e 2 de B cada (arquivos `desempenho/resultados/confirmacao-*.json`). Sem diferença entre as versões; os valores absolutos das duas ficaram acima dos do M7 por causa do estado da máquina. **Não substitui** as 6 rodadas oficiais (análise em [docs/desempenho.md](../../docs/desempenho.md#versão-final-entrega-e-gravação-v121)) |

Os prints 08 a 10 não são gerados pelo `gerar-prints.mjs` desta pasta. O 08 é gerado por [`evidencias/gerar-prints.mjs`](../gerar-prints.mjs) a partir do bloco de saída de `m6-massa.md` (regenerado na `v1.2` para mostrar os comandos com `-p agendafacil-carga`); o 09 e o 10 foram feitos na `v1.1` (a versão final é a `v1.2.1`; a correção dela não afeta o endpoint medido, ver a linha da confirmação acima) e mostram, em janela de terminal, o conteúdo dos arquivos indicados. Todos os prints desta pasta são renderizações de saídas registradas, e não capturas de tela. Nos prints 01 a 06, o comando do k6 no topo é o do experimento; as linhas logo abaixo (reinício da aplicação, `MASSA PRONTA` e aquecimento) vêm dos comandos anteriores da mesma rodada, registrados no mesmo log.

Os resumos de texto do k6 (prints 01 a 06 e `m7-terminal.log`) **truncam** os valores, e a tabela de `docs/desempenho.md` os **arredonda** a partir dos JSON: por isso pode haver diferença de 0,01 ms (ex.: B1, tempo médio 1,4291 ms no JSON, `1.42ms` no terminal, 1,43 na tabela).

![Comparativo A × B](prints/07-comparativo-A-B.png)

Os JSON completos de cada rodada (`<rodada>.json`) e os resumos (`<rodada>-resumo.json`) estão em [desempenho/resultados/](../../desempenho/resultados/). Os arquivos do aquecimento não são guardados.

Roteiro usado em cada rodada (Git Bash, Windows):

```bash
export SPRING_PROFILES_ACTIVE=carga
P="docker compose -p agendafacil-carga"
$P stop app; $P rm -f app; $P up -d app                       # banco zerado e massa gerada de novo
$P logs app | grep "MASSA PRONTA"                              # espera a massa
$P run --rm k6 run -e VUS=10 -e DURACAO=30s -e NOME=aquecimento-<rodada> carga.js   # descartado
$P run --rm k6 run -e VUS=<10|30> -e NOME=<rodada> carga.js
```
