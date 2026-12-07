// Gera os prints do M7 a partir dos arquivos das rodadas (não chama a API).
// Uso: node gerar-prints.mjs <PASTA_RESULTADOS> <LOG_TERMINAL> <PASTA_SAIDA>
// Ex.: node gerar-prints.mjs ../../desempenho/resultados m7-terminal.log prints
// Requer playwright-core e o Google Chrome instalado (mesmo padrão dos prints do M2 e do M3).
import { readFileSync, mkdirSync } from 'node:fs';
import { join } from 'node:path';
import { chromium } from 'playwright-core';

const [RES, LOG, OUT] = process.argv.slice(2);
mkdirSync(OUT, { recursive: true });

const rodadas = ['A-rodada1', 'B-rodada1', 'A-rodada2', 'B-rodada2', 'A-rodada3', 'B-rodada3'];
const resumo = Object.fromEntries(rodadas.map((n) => [n, JSON.parse(readFileSync(join(RES, `${n}-resumo.json`), 'utf8'))]));

// Trecho do log do terminal de cada rodada: do cabeçalho "===== NOME" até o próximo.
const log = readFileSync(LOG, 'utf8');
const trecho = (nome) => {
  const ini = log.indexOf(`===== ${nome}`);
  const fins = [log.indexOf('\n===== ', ini + 1), log.indexOf('\nFIM ', ini + 1)].filter((i) => i !== -1);
  return log.slice(ini, fins.length ? Math.min(...fins) : undefined)
    .replace(/\r/g, '')
    .replace(/\n[ \t]*(?=\n)/g, '\n')   // linhas só com espaços viram vazias
    .replace(/\n{3,}/g, '\n\n')         // sobras das linhas de progresso do k6
    .trimEnd();
};

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
const estilo = `body{margin:0;background:#1e1e1e;color:#d4d4d4;font:14px/1.45 Consolas,monospace}
pre{margin:0;padding:20px 24px;white-space:pre}
.t{background:#2d2d2d;color:#9cdcfe;padding:8px 24px;font-weight:bold}
.ok{color:#6a9955}`;

const mediana = (v) => [...v].sort((a, b) => a - b)[1];
const med = (exp, k) => mediana([1, 2, 3].map((i) => resumo[`${exp}-rodada${i}`][k]));
const f = (n, d = 2) => n.toLocaleString('pt-BR', { minimumFractionDigits: d, maximumFractionDigits: d });

const metricas = [
  ['Tempo médio (ms)', 'tempo_medio_ms'],
  ['p95 (ms)', 'p95_ms'],
  ['Requisições por segundo', 'rps'],
  ['Taxa de erros (%)', 'taxa_erros_pct'],
];

function comparativo() {
  const linhas = metricas.map(([rot, k]) => {
    const a = med('A', k), b = med('B', k);
    const varia = a === 0 ? (b === 0 ? '0' : '—') : `${b >= a ? '+' : ''}${f(((b - a) / a) * 100, 1)}%`;
    const porRodada = (e) => [1, 2, 3].map((i) => f(resumo[`${e}-rodada${i}`][k])).join(' · ');
    return `<tr><td>${rot}</td><td><b>${f(a)}</b><small>${porRodada('A')}</small></td><td><b>${f(b)}</b><small>${porRodada('B')}</small></td><td><b>${varia}</b></td></tr>`;
  }).join('');
  const barra = (k, max, unid) => ['A', 'B'].map((e) => {
    const v = med(e, k);
    return `<div class="b"><span>${e}</span><i style="width:${(v / max) * 100}%" class="${e}"></i><em>${f(v)} ${unid}</em></div>`;
  }).join('');
  return `<!doctype html><meta charset="utf-8"><style>
body{margin:0;padding:28px 32px;background:#fff;color:#1f2328;font:15px/1.5 "Segoe UI",system-ui,sans-serif;width:900px}
h1{font-size:20px;margin:0 0 4px}p{margin:0 0 18px;color:#59636e}
table{border-collapse:collapse;width:100%;margin-bottom:24px}th,td{border:1px solid #d1d9e0;padding:8px 10px;text-align:left;vertical-align:top}
th{background:#f6f8fa}small{display:block;color:#59636e;font-size:12px}
h2{font-size:15px;margin:14px 0 6px}.b{display:flex;align-items:center;gap:8px;margin:4px 0}.b span{width:16px;font-weight:bold}
.b i{display:block;height:18px;border-radius:3px}.b i.A{background:#4c78a8}.b i.B{background:#f58518}.b em{font-style:normal;font-size:13px}
</style><h1>M7 — GET /appointments/availability (v1.0, cd900cd)</h1>
<p>Mediana de 3 rodadas por experimento · A = 10 VUs, B = 30 VUs, 1 min cada · pausa de 0,1 s · massa de 567 registros · 2026-12-07</p>
<table><tr><th>Métrica</th><th>A (10 VUs)</th><th>B (30 VUs)</th><th>Variação</th></tr>${linhas}</table>
<h2>Requisições por segundo</h2>${barra('rps', 360, 'req/s')}
<h2>p95 (ms)</h2>${barra('p95_ms', 3, 'ms')}
<h2>Tempo médio (ms)</h2>${barra('tempo_medio_ms', 3, 'ms')}`;
}

const browser = await chromium.launch({ channel: 'chrome', headless: true });
const page = await browser.newPage({ viewport: { width: 1000, height: 400 }, deviceScaleFactor: 1.5 });

let n = 1;
const shot = async (html, arquivo) => {
  await page.setContent(html);
  await page.screenshot({ path: join(OUT, arquivo), fullPage: true });
  console.log(arquivo);
};

for (const nome of rodadas) {
  const r = resumo[nome];
  const html = `<!doctype html><meta charset="utf-8"><style>${estilo}</style>
<div class="t">$ docker compose -p agendafacil-carga run --rm k6 run -e VUS=${r.vus} -e NOME=${nome} carga.js</div>
<pre>${esc(trecho(nome)).replace(/✓/g, '<span class="ok">✓</span>')}</pre>`;
  await shot(html, `${String(n++).padStart(2, '0')}-${nome}.png`);
}
await shot(comparativo(), `${String(n++).padStart(2, '0')}-comparativo-A-B.png`);

await browser.close();
