import AsyncStorage from '@react-native-async-storage/async-storage';

import type { GuestBooking } from '@/api/types';
import {
  clearSavedBookings,
  listSavedBookings,
  removeSavedBooking,
  saveBooking,
  sortSaved,
} from '@/storage/savedBookings';

function booking(id: string, startsAt: string, status: GuestBooking['status'] = 'CONFIRMED'): GuestBooking {
  return {
    id,
    status,
    statusLabel: '',
    provider: { id: 'p', name: `Dr. ${id}`, address: null },
    service: { id: 's', name: 'Kontroll', durationMinutes: 30 },
    startsAt,
    endsAt: startsAt,
    previousStartsAt: null,
    confirmationExpiresAt: null,
    guestName: 'Vendég',
    guestEmail: 'vendeg@example.test',
    cancellable: true,
    reschedulable: true,
  };
}

describe('savedBookings', () => {
  beforeEach(() => AsyncStorage.clear());

  it('saves, updates by id, removes and clears', async () => {
    await saveBooking(booking('a', '2099-01-02T09:00:00Z'), 'token-a');
    await saveBooking(booking('b', '2099-01-01T09:00:00Z'), 'token-b');
    await saveBooking({ ...booking('a', '2099-01-03T09:00:00Z'), status: 'CANCELLED' }, 'token-a2');
    const items = await listSavedBookings();
    expect(items.map((item) => item.id)).toEqual(['b', 'a']);
    expect(items[1]).toMatchObject({ token: 'token-a2', status: 'CANCELLED', providerName: 'Dr. a' });
    // A vendég neve és e-mail címe nem kerül a tárolóba.
    expect(JSON.stringify(items)).not.toContain('vendeg@example.test');

    await removeSavedBooking('b');
    expect((await listSavedBookings()).map((item) => item.id)).toEqual(['a']);
    await clearSavedBookings();
    expect(await listSavedBookings()).toEqual([]);
  });

  it('survives corrupt storage', async () => {
    await AsyncStorage.setItem('saved-bookings', '{nem json');
    expect(await listSavedBookings()).toEqual([]);
  });

  it('puts upcoming active bookings first, then closed or past ones', () => {
    const now = new Date('2030-01-01T00:00:00Z');
    const item = (id: string, startsAt: string, status: GuestBooking['status']) => ({
      id, token: 't', providerName: '', serviceName: '', startsAt, status, savedAt: '',
    });
    const sorted = sortSaved(
      [
        item('past', '2029-01-01T00:00:00Z', 'CONFIRMED'),
        item('cancelled', '2030-02-01T00:00:00Z', 'CANCELLED'),
        item('later', '2030-03-01T00:00:00Z', 'CONFIRMED'),
        item('sooner', '2030-01-05T00:00:00Z', 'CONFIRMED'),
      ],
      now,
    );
    expect(sorted.map((entry) => entry.id)).toEqual(['sooner', 'later', 'past', 'cancelled']);
  });
});
