import type { BookingStatus } from '@/api/types';

const LABELS: Record<string, string> = {
  PENDING_CONFIRMATION: 'Megerősítésre vár',
  PENDING: 'Megerősítésre vár',
  CONFIRMED: 'Megerősítve',
  CANCELLED: 'Lemondva',
  EXPIRED: 'Lejárt',
};

/** A foglalás állapota magyarul (a mentett listához; a szerver válaszában `statusLabel` is van). */
export function statusLabel(status: BookingStatus): string {
  return LABELS[status] ?? status;
}
