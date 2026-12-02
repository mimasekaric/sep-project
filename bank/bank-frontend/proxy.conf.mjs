// Dev server proxy (npm start): /api -> bank-service over HTTPS.
// The backend certificate is verified against our CA (certs/out/ca/ca.crt), like nginx does in Docker.
import { readFileSync } from 'node:fs';

export default {
  '/api': {
    target: {
      protocol: 'https:',
      host: 'localhost',
      port: 7000,
      ca: readFileSync('../../certs/out/ca/ca.crt'),
    },
    secure: true,
    changeOrigin: true,
  },
};
