import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 100,
  duration: '1m',
  thresholds: {
    http_req_failed: ['rate<0.01'],
  },
};

export default function () {
  const payload = JSON.stringify({
    walletId: 1,
    idempotencyKey: `LOAD-${__VU}-${__ITER}`,
    billerCode: 'ELECTROCO',
    billReference: `BILL-${__VU}-${__ITER}`,
    amount: '10.00',
  });
  const response = http.post(
    'http://localhost:8080/api/payments',
    payload,
    { headers: { 'Content-Type': 'application/json' } });
  check(response, {
    'payment response received': (res) =>
        res.status >= 200 && res.status < 500,
  });
  sleep(0.01);
}
