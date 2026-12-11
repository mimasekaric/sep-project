import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Card number without spaces and dashes (the buyer may type "4242 4242 ..."). */
export function digitsOnly(value: string | null | undefined): string {
  return (value ?? '').replace(/[\s-]/g, '');
}

/** Luhn formula (spec 4b): from the right, double every second digit, subtract 9 if > 9; the sum must end in 0. */
export function luhnValid(pan: string): boolean {
  let sum = 0;
  let double = false;
  for (let i = pan.length - 1; i >= 0; i--) {
    let digit = pan.charCodeAt(i) - 48;
    if (double) {
      digit *= 2;
      if (digit > 9) {
        digit -= 9;
      }
    }
    sum += digit;
    double = !double;
  }
  return sum % 10 === 0;
}

export type CardBrand = 'VISA' | 'MASTERCARD' | null;

/** Accepted brands, recognized by the first digits of the card number. */
export function cardBrand(value: string | null | undefined): CardBrand {
  const pan = digitsOnly(value);
  if (/^4/.test(pan)) {
    return 'VISA';
  }
  if (/^(5[1-5]|2[2-7])/.test(pan)) {
    return 'MASTERCARD';
  }
  return null;
}

/** PAN: 13-19 digits, an accepted brand and a valid Luhn check digit. */
export const panValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const pan = digitsOnly(control.value);
  if (!pan) {
    return null; // Validators.required reports an empty field
  }
  if (!/^\d{13,19}$/.test(pan)) {
    return { panFormat: true };
  }
  if (!cardBrand(pan)) {
    return { brand: true };
  }
  return luhnValid(pan) ? null : { luhn: true };
};

/** MM/YY (spec 4c): month 01-12; the card is valid until the last day of that month. */
export const expiryValidator: ValidatorFn = (control: AbstractControl): ValidationErrors | null => {
  const value: string = control.value ?? '';
  if (!value) {
    return null;
  }
  const match = /^(0[1-9]|1[0-2])\/(\d{2})$/.exec(value);
  if (!match) {
    return { expiryFormat: true };
  }
  const month = Number(match[1]);
  const year = 2000 + Number(match[2]);
  // JavaScript months start at 0, so (year, month, 1) is the first day AFTER the card's last month
  const firstInvalidDay = new Date(year, month, 1);
  return new Date() < firstInvalidDay ? null : { expired: true };
};