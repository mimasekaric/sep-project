// Calls to the bank's mobile API (bank-service /api/mobile/**).
//
// The phone cannot use "localhost" of the computer, so the address is the computer's IP in the
// local network. Set it in .env (EXPO_PUBLIC_BANK_URL), see README.md.
const BANK_URL = process.env.EXPO_PUBLIC_BANK_URL ?? 'http://192.168.0.38:7080';

export interface LoginResult {
  token: string;
  name: string;
  expiresAt: string;
}

export interface Account {
  accountNumber: string;
  balance: number;
  currency: string;
}

export interface QrPreview {
  paymentId: string;
  payeeName: string;
  payeeAccount: string;
  amountRsd: number;
  purpose: string;
  payerAccount: string;
  payerBalance: number;
}

export interface QrPayResult {
  status: 'RESERVED' | 'DECLINED' | 'EXPIRED';
  amountRsd: number;
  balance: number;
}

/** Error from the bank, with a message that can be shown to the user. */
export class BankError extends Error {
  constructor(public status: number, message: string) {
    super(message);
  }
}

// Bank error codes -> text for the user
const MESSAGES: Record<string, string> = {
  INVALID_LOGIN: 'Pogrešno korisničko ime ili lozinka.',
  INVALID_QR: 'Ovo nije važeći IPS QR kod naše banke.',
  PAYMENT_ALREADY_PROCESSED: 'Ovaj QR kod je već plaćen.',
  PAYMENT_EXPIRED: 'Vreme za plaćanje je isteklo.',
};

async function call<T>(path: string, method: string, token: string | null, body?: unknown): Promise<T> {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  if (token) {
    headers.Authorization = 'Bearer ' + token;
  }

  let response: Response;
  try {
    response = await fetch(BANK_URL + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new BankError(0, 'Banka nije dostupna. Proverite da li ste na istoj mreži kao računar.');
  }

  if (response.status === 204) {
    return undefined as T;
  }
  const data = await response.json().catch(() => null);
  if (!response.ok) {
    if (response.status === 401 && token) {
      throw new BankError(401, 'Sesija je istekla, prijavite se ponovo.');
    }
    const code = data?.code as string | undefined;
    throw new BankError(response.status, (code && MESSAGES[code]) ?? 'Greška u banci, pokušajte ponovo.');
  }
  return data as T;
}

export const bankApi = {
  login: (username: string, password: string) =>
    call<LoginResult>('/api/mobile/login', 'POST', null, { username, password }),

  logout: (token: string) => call<void>('/api/mobile/logout', 'POST', token),

  accounts: (token: string) => call<Account[]>('/api/mobile/accounts', 'GET', token),

  preview: (token: string, qrText: string) =>
    call<QrPreview>('/api/mobile/qr/preview', 'POST', token, { qrText }),

  pay: (token: string, qrText: string) =>
    call<QrPayResult>('/api/mobile/qr/pay', 'POST', token, { qrText }),
};

/** 351.6 -> "351,60" */
export function formatMoney(amount: number): string {
  return amount.toFixed(2).replace('.', ',');
}

/** 18 digits -> "160-0000000001234-56" (bank-branch, number, control digits) */
export function formatAccount(account: string): string {
  if (account.length !== 18) {
    return account;
  }
  return account.substring(0, 3) + '-' + account.substring(3, 16) + '-' + account.substring(16);
}
