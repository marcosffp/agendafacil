// Tira prints do Swagger UI executando cada requisição pelo "Try it out".
// Uso: node prints.mjs <BASE_URL> <PASTA_SAIDA>
import { chromium } from 'playwright-core';

const [BASE, OUT] = process.argv.slice(2);

const shots = [
  { file: '02-get-services.png', method: 'get', path: '/services', params: {} },
  { file: '03-get-appointments.png', method: 'get', path: '/appointments', params: {} },
  { file: '04-get-appointment-por-id.png', method: 'get', path: '/appointments/{id}', params: { id: '2' } },
  { file: '05-availability-ok.png', method: 'get', path: '/appointments/availability', params: { serviceId: '1', date: '2027-03-10' } },
  { file: '06-availability-data-passada-400.png', method: 'get', path: '/appointments/availability', params: { serviceId: '1', date: '2020-01-01' } },
  { file: '07-availability-servico-inexistente-404.png', method: 'get', path: '/appointments/availability', params: { serviceId: '99', date: '2027-03-10' } },
  { file: '08-availability-data-invalida-400.png', method: 'get', path: '/appointments/availability', params: { serviceId: '1', date: '10/03/2027' } },
  { file: '09-get-appointment-inexistente-404.png', method: 'get', path: '/appointments/{id}', params: { id: '999' } },
];

const browser = await chromium.launch({ channel: 'chrome', headless: true });
const page = await browser.newPage({ viewport: { width: 1400, height: 1000 }, deviceScaleFactor: 1.5 });

async function abrir() {
  await page.goto(`${BASE}/swagger-ui/index.html`, { waitUntil: 'networkidle' });
  await page.waitForSelector('.opblock');
  // Mostra o corpo da resposta inteiro, sem a barra de rolagem interna do Swagger.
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
  for (const [nome, valor] of Object.entries(s.params)) {
    const input = bloco.locator(`tr[data-param-name="${nome}"] input`);
    await input.fill(valor);
  }
  await bloco.locator('button.execute').click();
  await bloco.locator('.live-responses-table .response-col_status').first().waitFor();
  await page.waitForTimeout(300);
  const status = (await bloco.locator('.live-responses-table tbody .response-col_status').first().innerText()).trim();
  // Recorta do topo da operação até o fim da resposta real do servidor (sem a documentação estática abaixo).
  await bloco.scrollIntoViewIfNeeded();
  const topo = await bloco.boundingBox();
  const fim = await bloco.locator('.live-responses-table').first().boundingBox();
  await page.screenshot({ path: `${OUT}/${s.file}`, fullPage: true,
    clip: { x: topo.x, y: topo.y + (await page.evaluate(() => window.scrollY)), width: topo.width,
            height: fim.y + fim.height - topo.y + 12 } });
  console.log(`${s.file}: HTTP ${status}`);
}

await browser.close();
