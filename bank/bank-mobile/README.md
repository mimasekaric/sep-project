# bank-mobile – the buyer's mobile bank app (Expo / React Native)

Logs in a bank customer, scans the IPS QR code shown on the bank's QR page and pays from the
logged-in customer's RSD account. It uses the bank-service mobile API (`/api/mobile/**`).

## Run on a phone (Expo Go)

1. Install **Expo Go** on the phone (Play Store / App Store). Phone and computer must be on the same network.
2. Start the backend: `docker compose up -d` (from the repo root). This also starts
   `bank-mobile-dev-proxy` on port 7080.
3. Tell the app where the bank is: copy `.env.example` to `.env` and put the computer's local IP
   (`ipconfig` → IPv4 address):
   ```
   EXPO_PUBLIC_BANK_URL=http://<computer-ip>:7080
   ```
4. Start the app:
   ```bash
   cd bank/bank-mobile
   npm install
   npx expo start --port 8090
   ```
   (port 8090 because 8081 is used by user-service). Scan the QR code from the terminal with
   Expo Go (Android) or the Camera app (iPhone).
5. Windows Firewall must allow incoming connections on ports **8090** (the app's code) and **7080** (the bank).

Test users: `marko`, `jelena`, `petar`, `ana`, `stefan` / `Password123!` (`ana` has only 100 RSD).

## Why HTTP (development only)

Expo Go cannot trust our own CA, so the phone talks plain HTTP to `bank-mobile-dev-proxy`, which
forwards **only** `/api/mobile/**` to bank-service over HTTPS (verified against our CA). bank-service itself
stays HTTPS-only. For the final version the app becomes a development build (`npx expo run:android`)
that trusts our CA, and the proxy is removed.
