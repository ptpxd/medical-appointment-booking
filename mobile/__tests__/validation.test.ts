import { hasErrors, isValidEmail, validateBooking, validateReview } from '@/domain/validation';

describe('validation', () => {
  it('matches the server rules for bookings', () => {
    expect(validateBooking({ guestName: ' ', guestEmail: 'rossz', privacyAccepted: false })).toEqual({
      guestName: 'Adja meg a nevét (legfeljebb 120 karakter).',
      guestEmail: 'Adjon meg érvényes e-mail címet.',
      privacyAccepted: 'A foglaláshoz el kell fogadnia az adatkezelési tájékoztatót.',
    });
    expect(hasErrors(validateBooking({ guestName: 'Árvíz Tűrő', guestEmail: 'a@b.hu', privacyAccepted: true }))).toBe(false);
    expect(validateBooking({ guestName: 'x'.repeat(121), guestEmail: 'a@b.hu', privacyAccepted: true }).guestName).toBeDefined();
  });

  it('matches the server rules for reviews', () => {
    expect(Object.keys(validateReview({ nickname: 'K', rating: 0, body: '', email: 'x' }))).toEqual([
      'nickname',
      'rating',
      'body',
      'email',
    ]);
    expect(hasErrors(validateReview({ nickname: 'Kati', rating: 5, body: 'Jó', email: 'kati@example.test' }))).toBe(false);
  });

  it('checks e-mail addresses like the server', () => {
    expect(isValidEmail(' elek@example.test ')).toBe(true);
    expect(isValidEmail('elek@example')).toBe(false);
    expect(isValidEmail('a b@example.test')).toBe(false);
  });
});
