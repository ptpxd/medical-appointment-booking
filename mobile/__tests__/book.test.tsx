import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import { ApiError, type PublicProvider } from '@/api/types';
import { BookingForm } from '@/screens/BookingForm';

import { router } from './routerMock';

jest.mock('expo-router', () => ({ router: require('./routerMock').router }));
jest.mock('@/api/endpoints', () => ({ api: { requestBooking: jest.fn() } }));
let mockKeyCounter = 0;
jest.mock('@/domain/idempotency', () => ({ newIdempotencyKey: () => `key-${++mockKeyCounter}` }));

const requestBooking = api.requestBooking as jest.Mock;

const provider: PublicProvider = {
  id: 'p1',
  name: 'Dr. Teszt',
  description: null,
  publicContact: null,
  address: '4024 Debrecen, Fő utca 1.',
  latitude: null,
  longitude: null,
  rating: null,
  services: [{ id: 's1', name: 'Kontroll', durationMinutes: 30, categoryId: null, categoryName: null }],
  photos: [],
  bookingEnabled: true, locationPrecise: false,
};

async function renderForm() {
  await render(
    <BookingForm
      provider={provider}
      serviceId="s1"
      initialSlotId="slot-1"
      openSlots={[{ id: 'slot-1', startsAt: '2099-01-15T09:00:00+01:00' }]}
    />,
  );
}

async function fillValidForm() {
  await fireEvent.changeText(screen.getByLabelText('Név'), 'Teszt Elek');
  await fireEvent.changeText(screen.getByLabelText('E-mail cím'), 'elek@example.test');
  await fireEvent.press(screen.getByRole('checkbox'));
}

describe('BookingForm', () => {
  beforeEach(() => {
    mockKeyCounter = 0;
    requestBooking.mockReset();
    router.replace.mockReset();
  });

  it('shows Hungarian field errors without calling the server', async () => {
    await renderForm();
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás elküldése' }));
    expect(screen.getByText('Adja meg a nevét (legfeljebb 120 karakter).')).toBeTruthy();
    expect(screen.getByText('Adjon meg érvényes e-mail címet.')).toBeTruthy();
    expect(requestBooking).not.toHaveBeenCalled();
  });

  it('retries with the same idempotency key and moves on only after success', async () => {
    requestBooking
      .mockRejectedValueOnce(new ApiError(0, 'network', 'Nincs kapcsolat', 'A kiszolgáló nem érhető el.'))
      .mockResolvedValueOnce({ bookingId: 'b1', status: 'PENDING_CONFIRMATION', confirmationExpiresAt: null, holdMinutes: 30 });
    await renderForm();
    await fillValidForm();
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás elküldése' }));
    expect(await screen.findByText('A kiszolgáló nem érhető el.')).toBeTruthy();
    expect(router.replace).not.toHaveBeenCalled();

    await fireEvent.press(screen.getByRole('button', { name: 'Újra' }));
    await waitFor(() => expect(router.replace).toHaveBeenCalledTimes(1));
    expect(requestBooking.mock.calls.map((call) => call[1])).toEqual(['key-1', 'key-1']);
    expect(router.replace.mock.calls[0][0]).toMatchObject({ pathname: '/booking-requested' });
  });

  it('offers alternatives on conflict and uses a new key for the new slot', async () => {
    requestBooking
      .mockRejectedValueOnce(
        new ApiError(409, 'conflict', 'Ütközés', 'Ez az időpont már nem foglalható.', {}, [
          { id: 'slot-2', serviceId: 's1', startsAt: '2099-01-16T10:30:00+01:00', endsAt: '2099-01-16T11:00:00+01:00' },
        ]),
      )
      .mockResolvedValueOnce({ bookingId: 'b2', status: 'PENDING_CONFIRMATION', confirmationExpiresAt: null, holdMinutes: 30 });
    await renderForm();
    await fillValidForm();
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás elküldése' }));
    expect(await screen.findByText('Ez az időpont már nem foglalható.')).toBeTruthy();

    await fireEvent.press(screen.getByText('10:30'));
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás elküldése' }));
    await waitFor(() => expect(router.replace).toHaveBeenCalled());
    expect(requestBooking.mock.calls[1][0].availabilitySlotId).toBe('slot-2');
    expect(requestBooking.mock.calls[1][1]).toBe('key-2');
  });

  it('shows server field errors next to the fields', async () => {
    requestBooking.mockRejectedValueOnce(
      new ApiError(400, 'validation', 'Érvénytelen kérés', 'Hibás adatok.', { guestEmail: 'Szerver: érvénytelen cím.' }),
    );
    await renderForm();
    await fillValidForm();
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás elküldése' }));
    expect(await screen.findByText('Szerver: érvénytelen cím.')).toBeTruthy();
    expect(router.replace).not.toHaveBeenCalled();
  });
});
