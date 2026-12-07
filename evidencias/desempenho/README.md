# Evidências do teste de desempenho (M7)

Execução de 2026-12-07, das 08:25 às 08:36, a partir de um **clone limpo da tag `v1.0`** (`git rev-parse HEAD` = `cd900cd7ac5a15d5d8587ba9e189c920eafddf87`), com o script [`desempenho/carga.js`](../../desempenho/carga.js) copiado para o clone (o script é posterior à tag e não altera a aplicação). Método, resultados e análise: [docs/desempenho.md](../../docs/desempenho.md).

| Arquivo | Conteúdo |
| --- | --- |
| [m7-terminal.log](m7-terminal.log) | Saída das 6 rodadas, na ordem A1, B1, A2, B2, A3, B3: reinício da aplicação, linha `MASSA PRONTA`, aquecimento descartado e resumo do k6 (linhas de progresso removidas) |
| [docker-stats/](docker-stats/) | Uso de CPU e memória dos containers da aplicação e do k6, uma amostra a cada ~9 s durante cada experimento (`docker stats --no-stream`; 100% = 1 núcleo, a VM do Docker tem 16) |
| [prints/01 a 06](prints/) | Resumo do k6 de cada rodada, gerado a partir de `m7-terminal.log` |
| [prints/07-comparativo-A-B.png](prints/07-comparativo-A-B.png) | Mediana das 3 rodadas de cada experimento, valores por rodada e variação de A para B |
| [gerar-prints.mjs](gerar-prints.mjs) | Gera os prints a partir dos arquivos (não chama a API): `node gerar-prints.mjs ../../desempenho/resultados m7-terminal.log prints` (precisa de `playwright-core` e do Chrome, como os prints do M2 e do M3) |
| [m6-massa.md](m6-massa.md) | Massa do perfil `carga` (M6) |
| [prints/08-massa-perfil-carga.png](prints/08-massa-perfil-carga.png) | Massa do perfil `carga`: `MASSA PRONTA: 567 registros` e 2 horários livres em 2027-03-10 (a partir de `m6-massa.md`) |
| [prints/09-docker-stats-B-rodada1.png](prints/09-docker-stats-B-rodada1.png) | CPU e memória durante o experimento B, rodada 1 (a partir de `docker-stats/B-rodada1-docker-stats.txt`) |
| [k6-validacao-thresholds.txt](k6-validacao-thresholds.txt) e [prints/10-k6-validacao-thresholds.png](prints/10-k6-validacao-thresholds.png) | Validação do `carga.js` com os `thresholds` da `v1.1` (10 s, sem aquecimento, macOS): ✓ nos dois critérios. **Não é medição** e não entra na análise |

Os prints 08 a 10 mostram, em janela de terminal, o conteúdo dos arquivos indicados.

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
