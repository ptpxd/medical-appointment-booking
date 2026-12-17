import AsyncStorage from '@react-native-async-storage/async-storage';
import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';

import { api } from '@/api/endpoints';
import { ApiError, type GuestBooking } from '@/api/types';
import ManageBookingScreen from '@/app/bookings/manage';
import { ManageBooking } from '@/screens/ManageBooking';
import { listSavedBookings } from '@/storage/savedBookings';

import { params } from './routerMock';

jest.mock('expo-router', () => ({
  router: require('./routerMock').router,
  useLocalSearchParams: () => require('./routerMock').params.current,
}));
jest.mock('@/api/endpoints', () => ({
  api: { booking: jest.fn(), availability: jest.fn(), rescheduleBooking: jest.fn(), cancelBooking: jest.fn() },
}));

const mocked = api as unknown as Record<string, jest.Mock>;

const booking: GuestBooking = {
  id: 'b1',
  status: 'CONFIRMED',
  statusLabel: 'Megerősítve',
  provider: { id: 'p1', name: 'Dr. Teszt', address: 'Debrecen' },
  service: { id: 's1', name: 'Kontroll', durationMinutes: 30 },
  startsAt: '2099-01-15T09:00:00+01:00',
  endsAt: '2099-01-15T09:30:00+01:00',
  previousStartsAt: null,
  confirmationExpiresAt: null,
  guestName: 'Teszt Elek',
  guestEmail: 'elek@example.test',
  cancellable: true,
  reschedulable: true,
};

const slots = [
  { id: 'current', serviceId: 's1', localStartsAt: '2099-01-15T09:00:00+01:00', localEndsAt: '' },
  { id: 'other', serviceId: 's1', localStartsAt: '2099-01-15T10:30:00+01:00', localEndsAt: '' },
];

describe('ManageBooking', () => {
  beforeEach(async () => {
    await AsyncStorage.clear();
    Object.values(mocked).forEach((mock) => mock.mockReset());
    mocked.availability.mockResolvedValue(slots);
  });

  it('reschedules to another free slot, shows the previous time and saves the booking', async () => {
    mocked.rescheduleBooking.mockResolvedValue({
      ...booking,
      startsAt: '2099-01-15T10:30:00+01:00',
      previousStartsAt: booking.startsAt,
    });
    await render(<ManageBooking initial={booking} token="tok" justConfirmed={false} />);
    // A jelenlegi időpont nem választható.
    expect(await screen.findByText('10:30')).toBeTruthy();
    expect(screen.queryByText('09:00')).toBeNull();

    await fireEvent.press(screen.getByText('10:30'));
    await fireEvent.press(screen.getByRole('button', { name: /Módosítás erre/ }));
    expect(await screen.findByText(/Az időpontot módosítottuk/)).toBeTruthy();
    expect(screen.getByText(/Korábbi időpont/)).toBeTruthy();
    expect(mocked.rescheduleBooking).toHaveBeenCalledWith('b1', 'tok', 'other');
    await waitFor(async () => expect((await listSavedBookings())[0]).toMatchObject({ id: 'b1', token: 'tok', startsAt: '2099-01-15T10:30:00+01:00' }));
  });

  it('keeps the booking unchanged when the new slot was taken meanwhile', async () => {
    mocked.rescheduleBooking.mockRejectedValue(new ApiError(409, 'conflict', 'Ütközés', 'Ez az időpont már nem foglalható.'));
    await render(<ManageBooking initial={booking} token="tok" justConfirmed={false} />);
    await fireEvent.press(await screen.findByText('10:30'));
    await fireEvent.press(screen.getByRole('button', { name: /Módosítás erre/ }));
    expect(await screen.findByText('Ez az időpont már nem foglalható.')).toBeTruthy();
    expect(screen.queryByText(/Korábbi időpont/)).toBeNull();
    await waitFor(() => expect(mocked.availability).toHaveBeenCalledTimes(2));
  });

  it('cancels only after the confirmation question', async () => {
    mocked.cancelBooking.mockResolvedValue({ ...booking, status: 'CANCELLED', statusLabel: 'Lemondva', cancellable: false, reschedulable: false });
    await render(<ManageBooking initial={booking} token="tok" justConfirmed={false} />);
    await fireEvent.press(screen.getByRole('button', { name: 'Foglalás lemondása' }));
    expect(mocked.cancelBooking).not.toHaveBeenCalled();
    await fireEvent.press(screen.getByRole('button', { name: 'Igen, lemondom' }));
    expect(await screen.findByText(/A foglalást lemondtuk/)).toBeTruthy();
    expect(screen.getByText('Állapot: Lemondva')).toBeTruthy();
    expect(screen.queryByRole('button', { name: 'Foglalás lemondása' })).toBeNull();
  });

  it('explains an invalid link without showing any booking data', async () => {
    params.current = { id: 'b1', token: 'hamis' };
    mocked.booking.mockRejectedValue(new ApiError(404, 'not-found', 'Nem található', 'Nem található.'));
    await render(<ManageBookingScreen />);
    expect(await screen.findByText('A hivatkozás nem érvényes')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Új kezelő hivatkozás kérése' })).toBeTruthy();
    expect(screen.queryByText('Dr. Teszt')).toBeNull();
  });
});
