// Tira prints do Swagger UI executando cada requisição pelo "Try it out" (M3: POST e PATCH).
// Uso: node gerar-prints.mjs <BASE_URL> <PASTA_SAIDA>
// Pré-condição: os agendamentos de ../m3-agendar-cancelar.md já existem (ids 2 cancelado e 3 ativo).
import { chromium } from 'playwright-core';

const [BASE, OUT] = process.argv.slice(2);
const corpo = (o) => JSON.stringify(o, null, 2);
const ana = { clientName: 'Gabriela Reis', clientContact: 'gabi@email.com', serviceId: 1 };

const shots = [
  { file: '02-post-criado-201.png', method: 'post', path: '/appointments', body: corpo({ ...ana, startAt: '2027-03-12T10:00' }) },
  { file: '03-post-conflito-409.png', method: 'post', path: '/appointments', body: corpo({ ...ana, startAt: '2027-03-10T10:30' }) },
  { file: '04-post-encostado-201.png', method: 'post', path: '/appointments', body: corpo({ ...ana, startAt: '2027-03-12T11:00' }) },
  { file: '05-post-data-passada-400.png', method: 'post', path: '/appointments', body: corpo({ ...ana, startAt: '2020-01-01T10:00' }) },
  { file: '06-post-fora-do-horario-400.png', method: 'post', path: '/appointments', body: corpo({ ...ana, startAt: '2027-03-12T17:30' }) },
  { file: '07-post-sem-contato-400.png', method: 'post', path: '/appointments', body: corpo({ clientName: 'Gabriela Reis', serviceId: 1, startAt: '2027-03-12T14:00' }) },
  { file: '08-post-servico-inexistente-404.png', method: 'post', path: '/appointments', body: corpo({ ...ana, serviceId: 99, startAt: '2027-03-12T14:00' }) },
  { file: '09-patch-cancelado-200.png', method: 'patch', path: '/appointments/{id}/cancel', params: { id: '3' } },
  { file: '10-patch-ja-cancelado-409.png', method: 'patch', path: '/appointments/{id}/cancel', params: { id: '3' } },
  { file: '11-patch-inexistente-404.png', method: 'patch', path: '/appointments/{id}/cancel', params: { id: '999' } },
  { file: '12-availability-apos-cancelar.png', method: 'get', path: '/appointments/availability', params: { serviceId: '1', date: '2027-03-10' } },
];

const browser = await chromium.launch({ channel: 'chrome', headless: true });
const page = await browser.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 1.5 });

async function abrir() {
  await page.goto(`${BASE}/swagger-ui/index.html`, { waitUntil: 'networkidle' });
  await page.waitForSelector('.opblock');
  await page.addStyleTag({ content: '.highlight-code > .microlight, .responses-inner pre { max-height: none !important; }' });
}

await abrir();
await page.screenshot({ path: `${OUT}/01-swagger-visao-geral.png`, fullPage: true });

for (const s of shots) {
  await abrir();
  const bloco = page.locator(`.opblock-${s.method}`).filter({
    has: page.locator('.opblock-summary-path', { hasText: new RegExp(`^${s.path.replace(/[{}]/g, '\\$&')}$`) }),
  }).first();
  await bloco.locator('.opblock-summary').first().click();
  await bloco.locator('.try-out__btn').click();
  for (const [nome, valor] of Object.entries(s.params ?? {})) {
    await bloco.locator(`tr[data-param-name="${nome}"] input`).fill(valor);
  }
  if (s.body) {
    await bloco.locator('textarea.body-param__text').fill(s.body);
  }
  await bloco.locator('button.execute').click();
  await bloco.locator('.live-responses-table .response-col_status').first().waitFor();
  await page.waitForTimeout(300);
  const status = (await bloco.locator('.live-responses-table tbody .response-col_status').first().innerText()).trim();
  await bloco.scrollIntoViewIfNeeded();
  const topo = await bloco.boundingBox();
  const fim = await bloco.locator('.live-responses-table').first().boundingBox();
  await page.screenshot({ path: `${OUT}/${s.file}`, fullPage: true,
    clip: { x: topo.x, y: topo.y + (await page.evaluate(() => window.scrollY)), width: topo.width,
            height: fim.y + fim.height - topo.y + 12 } });
  console.log(`${s.file}: HTTP ${status}`);
}

await browser.close();
