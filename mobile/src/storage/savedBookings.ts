import AsyncStorage from '@react-native-async-storage/async-storage';

import type { BookingStatus, GuestBooking } from '@/api/types';

/**
 * „Foglalásaim”: a megnyitott foglalások kezelési adatai csak ezen az eszközön (natívan az alkalmazás tárhelye,
 * weben a böngésző localStorage-e). A hiteles állapot mindig a szerveré; ez csak kényelmi lista.
 */
export interface SavedBooking {
  id: string;
  token: string;
  providerName: string;
  serviceName: string;
  startsAt: string;
  status: BookingStatus;
  savedAt: string;
}

const KEY = 'saved-bookings';
const ACTIVE: BookingStatus[] = ['PENDING_CONFIRMATION', 'CONFIRMED'];

async function read(): Promise<SavedBooking[]> {
  const raw = await AsyncStorage.getItem(KEY);
  if (!raw) return [];
  try {
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed.filter((item) => item && typeof item.id === 'string') : [];
  } catch {
    return [];
  }
}

async function write(items: SavedBooking[]): Promise<void> {
  await AsyncStorage.setItem(KEY, JSON.stringify(items));
}

/** Jövőbeli aktív foglalások időrendben elöl, utánuk a lezárt vagy lezajlott foglalások. */
export function sortSaved(items: SavedBooking[], now = new Date()): SavedBooking[] {
  const upcoming = (item: SavedBooking) => ACTIVE.includes(item.status) && new Date(item.startsAt) > now;
  return [...items].sort((a, b) => {
    const rank = Number(upcoming(b)) - Number(upcoming(a));
    return rank !== 0 ? rank : new Date(a.startsAt).getTime() - new Date(b.startsAt).getTime();
  });
}

export async function listSavedBookings(): Promise<SavedBooking[]> {
  return sortSaved(await read());
}

/** Mentés vagy frissítés a szerver aktuális adatával (azonos azonosítónál felülírja a régit). */
export async function saveBooking(booking: GuestBooking, token: string): Promise<void> {
  const items = (await read()).filter((item) => item.id !== booking.id);
  items.push({
    id: booking.id,
    token,
    providerName: booking.provider.name,
    serviceName: booking.service.name,
    startsAt: booking.startsAt,
    status: booking.status,
    savedAt: new Date().toISOString(),
  });
  await write(items);
}

export async function removeSavedBooking(id: string): Promise<void> {
  await write((await read()).filter((item) => item.id !== id));
}

export async function clearSavedBookings(): Promise<void> {
  await AsyncStorage.removeItem(KEY);
}
