import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  scenarios: {
    payments: {
      executor: 'constant-arrival-rate',
      rate: 100,
      timeUnit: '1s',
      duration: '1m',
      preAllocatedVUs: 100,
      maxVUs: 300,
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    dropped_iterations: ['count==0'],
    checks: ['rate>0.99'],
  },
};

export default function () {
  const payload = JSON.stringify({
    walletId: Number(__ENV.PAYLINK_LOAD_WALLET_ID || 1),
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
