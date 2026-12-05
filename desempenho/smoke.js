// Script mínimo do M1: valida a instalação do k6 contra GET /services.
// Docker:  docker compose run --rm k6 run smoke.js
// Local:   cd desempenho && k6 run smoke.js
import http from 'k6/http';
import { check } from 'k6';

const BASE = __ENV.BASE_URL || 'http://localhost:8080';

export const options = {
  vus: 1,
  iterations: 5,
  thresholds: { http_req_failed: ['rate==0'] },
};

export default function () {
  const res = http.get(`${BASE}/services`);
  check(res, {
    'status 200': (r) => r.status === 200,
    'lista de serviços': (r) => Array.isArray(r.json()),
  });
}
