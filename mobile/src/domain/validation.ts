/**
 * Kliensoldali előellenőrzés a backend szabályaival és üzeneteivel (GuestBookingService, ReviewService), hogy a
 * hibák azonnal látszódjanak. A végső döntés mindig a szerveré; az ő mezőhibái ugyanígy jelennek meg.
 */
export type FieldErrors = Record<string, string>;

const EMAIL = /^[^@\s]{1,64}@[^@\s]+\.[^@\s]+$/;

export function isValidEmail(value: string): boolean {
  const email = value.trim();
  return email.length <= 254 && EMAIL.test(email);
}

export function validateBooking(input: { guestName: string; guestEmail: string; privacyAccepted: boolean }): FieldErrors {
  const errors: FieldErrors = {};
  const name = input.guestName.trim();
  if (!name || name.length > 120) errors.guestName = 'Adja meg a nevét (legfeljebb 120 karakter).';
  if (!isValidEmail(input.guestEmail)) errors.guestEmail = 'Adjon meg érvényes e-mail címet.';
  if (!input.privacyAccepted) errors.privacyAccepted = 'A foglaláshoz el kell fogadnia az adatkezelési tájékoztatót.';
  return errors;
}

export function validateReview(input: { nickname: string; rating: number; body: string; email: string }): FieldErrors {
  const errors: FieldErrors = {};
  const nickname = input.nickname.trim();
  if (nickname.length < 2 || nickname.length > 40) errors.nickname = 'A becenév 2–40 karakter lehet.';
  if (!Number.isInteger(input.rating) || input.rating < 1 || input.rating > 5) {
    errors.rating = 'Válasszon 1 és 5 közötti értékelést.';
  }
  const body = input.body.trim();
  if (!body || body.length > 2000) errors.body = 'A vélemény szövege 1–2000 karakter lehet.';
  if (!isValidEmail(input.email)) errors.email = 'Adjon meg érvényes e-mail címet.';
  return errors;
}

export function hasErrors(errors: FieldErrors): boolean {
  return Object.keys(errors).length > 0;
}
