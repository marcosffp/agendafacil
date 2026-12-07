// Gera os prints das evidências que eram só texto (logs e saídas de terminal) e captura o relatório
// HTML do Cucumber. Não chama a API nem roda testes: lê os arquivos de evidência já gravados, que são
// a saída real das execuções, e os mostra numa janela no estilo de terminal. O cabeçalho de cada print
// diz de qual arquivo ele veio.
//
// Uso (a partir da raiz do repositório; mesmo padrão dos prints do M2, M3 e M7):
//   mkdir -p /tmp/prints && cp evidencias/gerar-prints.mjs /tmp/prints/
//   (cd /tmp/prints && npm init -y >/dev/null && npm i playwright-core@1.49.1)
//   node /tmp/prints/gerar-prints.mjs "$PWD/evidencias"
// Requer o Google Chrome instalado.
import { readFileSync, mkdirSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { pathToFileURL } from 'node:url';
import { chromium } from 'playwright-core';

const EVID = process.argv[2];
if (!EVID) throw new Error('Uso: node gerar-prints.mjs <pasta evidencias>');

// fonte: arquivo relativo a evidencias/; blocos: índices dos blocos ``` (contados a partir de "apos");
// incluir/excluir: filtros de linha; html: captura de tela do próprio arquivo HTML.
// Linhas das contraprovas: cabeçalho e diff da alteração, comando, log do tratador, resultado e asserção que falhou.
const CONTRA = /^#|^[-+@]|^\$ |GlobalExceptionHandler|Tests run: .* -- in |<<< FAILURE!$|AssertionFailedError|AssertionError|^\[[^\]]*\] $|expected:|but was:|BUILD/;

const PRINTS = [
  { fonte: 'bdd/cucumber-report.html', saida: 'bdd/prints/01-relatorio-cucumber.png', resumo: 'bdd/prints/00-resumo-cucumber.png', html: true },
  { fonte: 'bdd/m4-bdd-terminal.log', saida: 'bdd/prints/02-execucao-cucumber.png',
    titulo: 'BDD - docker compose run --rm test test -Dtest=RunCucumberTest' },
  { fonte: 'bdd/m4-testes.log', saida: 'bdd/prints/03-suite-completa.png',
    titulo: 'Suíte completa - docker compose run --rm test' },
  { fonte: 'falhas/m5-falhas-terminal.log', saida: 'falhas/prints/01-execucao-fault-injection.png',
    titulo: 'Fault Injection - docker compose run --rm test test -Dtest=InjecaoDeFalhasTest',
    incluir: /^#|Running|FI[1-5](-variante)? \||GlobalExceptionHandler|Tests run:|BUILD/ },
  { fonte: ['falhas/contraprovas/1-fi1-sem-transactional.log'], saida: 'falhas/prints/02-contraprova-sem-transactional.png',
    titulo: 'Contraprova 1 - sem @Transactional na criação: o FI1 falha (PENDING órfão)', incluir: CONTRA, ate: '[INFO] Results:' },
  { fonte: ['falhas/contraprovas/2-fi2-save-sem-flush.log'], saida: 'falhas/prints/03-contraprova-save-sem-flush.png',
    titulo: 'Contraprova 2 - save sem flush no cancelamento: o FI2 falha dentro da transação', incluir: CONTRA, ate: '[INFO] Results:' },
  { fonte: ['falhas/contraprovas/3a-fi5-dado-em-memoria.log', 'falhas/contraprovas/3b-fi5-dado-em-memoria-fi5-anterior.log'], saida: 'falhas/prints/04-contraprova-fi5-dado-em-memoria.png',
    titulo: 'Contraprova 3 - criação que confia no dado corrompido: o FI5 atual e o anterior falham', incluir: CONTRA, ate: '[INFO] Results:' },
  { fonte: ['falhas/contraprovas/4a-fi5-sem-ponto-de-injecao-fi5-anterior.log', 'falhas/contraprovas/4b-fi5-sem-ponto-de-injecao-fi5-atual.log'], saida: 'falhas/prints/05-contraprova-fi5-sem-ponto-de-injecao.png',
    titulo: 'Contraprova 4 - criação que pula o ponto de injeção: o FI5 anterior passa, o atual falha', incluir: CONTRA, ate: '[INFO] Results:' },
  { fonte: 'desempenho/m6-massa.md', blocos: [0], saida: 'desempenho/prints/08-massa-perfil-carga.png',
    titulo: 'Massa do perfil carga: 567 registros e 2 horários livres em 2027-03-10' },
  { fonte: 'falhas/contraprova-isolamento-fi4.log', saida: 'falhas/prints/06-contraprova-isolamento-fi4.png',
    titulo: 'Contraprova 5 - isolamento do FI4: antes da correção falham 5 testes; depois, só FI1 a FI4' },
];

const blocosDe = (texto, apos, indices) => {
  const base = apos ? texto.slice(texto.indexOf(apos)) : texto;
  const blocos = [...base.matchAll(/```[a-z]*\n([\s\S]*?)```/g)].map((m) => m[1].trimEnd());
  return indices.map((i) => {
    if (blocos[i] === undefined) throw new Error(`bloco ${i} inexistente`);
    return blocos[i];
  }).join('\n\n');
};

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;');
const cor = (linha) => {
  const l = esc(linha);
  if (/✘|\[ERROR\]|FAILURE| ERROR \d+ ---|but was|expected:|^\s*✗ /.test(linha)) return `<span class="er">${l}</span>`;
  if (/✔|BUILD SUCCESS|Failures: 0, Errors: 0|^\s*✓ |checks\.+: 100/.test(linha)) return `<span class="ok">${l}</span>`;
  if (/ WARN |WARN  /.test(linha)) return `<span class="wa">${l}</span>`;
  if (/^\$ |^#/.test(linha)) return `<span class="cm">${l}</span>`;
  return l;
};

const estilo = `body{margin:0;background:#1e1e1e;color:#d4d4d4;font:13px/1.45 Menlo,Consolas,monospace;width:1500px}
.t{background:#2d2d2d;color:#9cdcfe;padding:10px 22px;font:bold 14px system-ui,sans-serif}
.t small{display:block;color:#8a8a8a;font:12px Menlo,Consolas,monospace;margin-top:2px}
pre{margin:0;padding:16px 22px;white-space:pre-wrap;word-break:break-all}
.ok{color:#6a9955}.er{color:#f48771}.wa{color:#dcdcaa}.cm{color:#808080}`;

const browser = await chromium.launch({ channel: 'chrome', headless: true });
const page = await browser.newPage({ viewport: { width: 1500, height: 100 }, deviceScaleFactor: 1.5 });

for (const p of PRINTS) {
  const destino = join(EVID, p.saida);
  mkdirSync(dirname(destino), { recursive: true });
  if (p.html) {
    await page.setViewportSize({ width: 1400, height: 900 });
    await page.goto(pathToFileURL(join(EVID, p.fonte)).href, { waitUntil: 'load' });
    await page.waitForTimeout(1500);
    // O relatório abre com as funcionalidades recolhidas: expande todas antes da captura.
    for (let i = 0; i < 10; i++) {
      const fechados = page.locator('[aria-expanded="false"]');
      if (await fechados.count() === 0) break;
      await fechados.first().click();
      await page.waitForTimeout(300);
    }
    await page.setViewportSize({ width: 1400, height: 100 });
    await page.screenshot({ path: destino, fullPage: true });
    if (p.resumo) {
      // Recorte só do cabeçalho do relatório (versão, total aprovado e duração).
      await page.screenshot({ path: join(EVID, p.resumo), fullPage: true, clip: { x: 0, y: 0, width: 1400, height: 180 } });
      console.log(p.resumo);
    }
    await page.setViewportSize({ width: 1500, height: 100 });
  } else {
    // fonte pode ser uma lista: os arquivos são lidos em ordem e mostrados no mesmo print.
    const fontes = [].concat(p.fonte);
    const ler = (f) => {
      let t = readFileSync(join(EVID, f), 'utf8').replace(/\r/g, '').replace(/\x1b\[[0-9;]*m/g, '');
      if (p.ate && t.includes(p.ate)) t = t.slice(0, t.indexOf(p.ate));
      return t.trimEnd();
    };
    let texto = fontes.map(ler).join('\n\n');
    if (p.blocos) texto = blocosDe(texto, p.apos, p.blocos);
    let linhas = texto.split('\n');
    if (p.incluir) linhas = linhas.filter((l) => p.incluir.test(l));
    if (p.excluir) linhas = linhas.filter((l) => !p.excluir.test(l));
    const html = `<!doctype html><meta charset="utf-8"><style>${estilo}</style>
<div class="t">${esc(p.titulo)}<small>${fontes.map((f) => 'evidencias/' + esc(f)).join(' + ')} (saída real registrada; trechos irrelevantes filtrados quando indicado no README da pasta)</small></div>
<pre>${linhas.map(cor).join('\n')}</pre>`;
    await page.setContent(html);
    await page.screenshot({ path: destino, fullPage: true });
  }
  console.log(p.saida);
}

await browser.close();
