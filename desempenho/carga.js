// Teste de desempenho do M7: GET /appointments/availability com a massa do perfil "carga".
// Docker:  docker compose -p agendafacil-carga run --rm k6 run -e VUS=10 -e NOME=teste-A carga.js
// Local:   cd desempenho && k6 run -e VUS=10 -e NOME=teste-A carga.js
// Use NOME começando com "teste-" (ignorado pelo Git): A-rodadaN e B-rodadaN são as rodadas oficiais do M7.
// Variáveis: BASE_URL, SERVICE_ID (1), DATA (2027-03-10), VUS (10), DURACAO (1m), NOME, MASSA_MINIMA (567).
// Sem internet: remover o import do textSummary e a linha "stdout" do handleSummary.
import http from 'k6/http';
import { check, sleep } from 'k6';
import { textSummary } from 'https://jslib.k6.io/k6-summary/0.0.2/index.js';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const SERVICE_ID = __ENV.SERVICE_ID || '1';
const DATA = __ENV.DATA || '2027-03-10';
const VUS = Number(__ENV.VUS || 10);
const DURACAO = __ENV.DURACAO || '1m';
const NOME = __ENV.NOME || `exp-${VUS}vus`;
const MASSA_MINIMA = Number(__ENV.MASSA_MINIMA || 567);

// thresholds = critério de aprovação do teste (SLO de referência), não mudam a carga gerada.
// Valores de um SLO de referência didática: p95 < 2 s e erros < 1%.
// Referência didática adotada para a análise, não um requisito formal do projeto (docs/desempenho.md).
// Adicionados depois das 6 rodadas do M7, que usaram este script sem thresholds (commit 149966b).
export const options = {
  vus: VUS,
  duration: DURACAO,
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'max'],
  thresholds: {
    http_req_duration: ['p(95)<2000'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  const servicos = http.get(`${BASE}/services`);
  if (servicos.status !== 200) {
    throw new Error(`API indisponível (status ${servicos.status}). Teste abortado.`);
  }
  const agendamentos = http.get(`${BASE}/appointments`);
  const total = agendamentos.status === 200 ? agendamentos.json().length : 0;
  if (total < MASSA_MINIMA) {
    throw new Error(`Massa incompleta: ${total} de ${MASSA_MINIMA}. Aguarde "MASSA PRONTA" no log.`);
  }
}

export default function () {
  const res = http.get(`${BASE}/appointments/availability?serviceId=${SERVICE_ID}&date=${DATA}`);
  check(res, {
    'status 200': (r) => r.status === 200,
    'tem lista de horários': (r) => r.status === 200 && Array.isArray(r.json('slots')),
    // Conta os horários livres (a massa deixa 2 por dia); quais são (12:00 e 17:00) foi conferido no M6.
    '2 horários livres (12:00 e 17:00)': (r) => r.status === 200 && r.json('slots').length === 2,
  });
  sleep(0.1);
}

export function handleSummary(data) {
  const m = data.metrics;
  const resumo = {
    experimento: NOME,
    vus: VUS,
    duracao: DURACAO,
    data_consultada: DATA,
    tempo_medio_ms: m.http_req_duration.values.avg,
    mediana_ms: m.http_req_duration.values.med,
    p95_ms: m.http_req_duration.values['p(95)'],
    max_ms: m.http_req_duration.values.max,
    rps: m.http_reqs.values.rate,
    taxa_erros_pct: m.http_req_failed.values.rate * 100,
    total_requisicoes: m.http_reqs.values.count,
    checks_ok_pct: m.checks.values.rate * 100,
  };
  return {
    stdout: textSummary(data, { indent: ' ', enableColors: false }),
    [`resultados/${NOME}.json`]: JSON.stringify(data, null, 2),
    [`resultados/${NOME}-resumo.json`]: JSON.stringify(resumo, null, 2),
  };
}
