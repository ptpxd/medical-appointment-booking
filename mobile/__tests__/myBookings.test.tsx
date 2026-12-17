import AsyncStorage from '@react-native-async-storage/async-storage';
import { fireEvent, render, screen, waitFor } from '@testing-library/react-native';

import MyBookingsScreen from '@/app/(tabs)/my-bookings';
import { listSavedBookings, saveBooking } from '@/storage/savedBookings';

import { router } from './routerMock';

jest.mock('expo-router', () => {
  const React = require('react');
  return {
    router: require('./routerMock').router,
    useFocusEffect: (effect: () => void) => React.useEffect(effect, [effect]),
  };
});

const ID = '3f2b9a1e-4c6d-4e8f-9a0b-1c2d3e4f5a6b';

describe('MyBookingsScreen', () => {
  beforeEach(async () => {
    await AsyncStorage.clear();
    router.push.mockReset();
  });

  it('opens a pasted email link in the app and rejects other text', async () => {
    await render(<MyBookingsScreen />);
    await fireEvent.changeText(screen.getByLabelText('Hivatkozás a levélből'), 'https://example.hu/valami');
    await fireEvent.press(screen.getByRole('button', { name: 'Megnyitás' }));
    expect(screen.getByText(/Ez nem érvényes foglalási vagy vélemény-hivatkozás/)).toBeTruthy();
    expect(router.push).not.toHaveBeenCalled();

    await fireEvent.changeText(
      screen.getByLabelText('Hivatkozás a levélből'),
      `https://booking.example.hu/bookings/manage?id=${ID}&token=abc`,
    );
    await fireEvent.press(screen.getByRole('button', { name: 'Megnyitás' }));
    expect(router.push).toHaveBeenCalledWith({ pathname: '/bookings/manage', params: { id: ID, token: 'abc' } });
  });

  it('lists saved bookings and clears them only after confirmation', async () => {
    await saveBooking(
      {
        id: ID, status: 'CONFIRMED', statusLabel: '', provider: { id: 'p', name: 'Dr. Mentett', address: null },
        service: { id: 's', name: 'Kontroll', durationMinutes: 30 }, startsAt: '2099-01-15T09:00:00+01:00',
        endsAt: '', previousStartsAt: null, confirmationExpiresAt: null, guestName: '', guestEmail: '',
        cancellable: true, reschedulable: true,
      },
      'tok',
    );
    await render(<MyBookingsScreen />);
    expect(await screen.findByText('Dr. Mentett')).toBeTruthy();
    expect(screen.getByText('Megerősítve')).toBeTruthy();

    await fireEvent.press(screen.getByRole('button', { name: 'Összes törlése' }));
    expect(await listSavedBookings()).toHaveLength(1);
    await fireEvent.press(screen.getByRole('button', { name: 'Igen, mindet törlöm' }));
    await waitFor(() => expect(screen.queryByText('Dr. Mentett')).toBeNull());
    expect(await listSavedBookings()).toHaveLength(0);
  });
});
