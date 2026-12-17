/**
 * A backend publikus API-jának típusai (specs/009-mobile-api-reschedule/contracts/public-api.yaml és
 * specs/010-expo-patient-app/contracts/public-api-additions.yaml). Az időpontok ISO-8601 szövegek eltolással.
 */

export type BookingStatus = 'PENDING_CONFIRMATION' | 'CONFIRMED' | 'CANCELLED' | 'EXPIRED' | 'PENDING';

export interface PublicServiceSummary {
  id: string;
  name: string;
  durationMinutes: number | null;
  categoryId: string | null;
  categoryName: string | null;
}

export interface PublicPhoto {
  id: string;
  caption: string | null;
  url: string;
}

export interface Rating {
  average: number;
  total: number;
}

export interface PublicProvider {
  id: string;
  name: string;
  description: string | null;
  publicContact: string | null;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  rating: Rating | null;
  services: PublicServiceSummary[];
  photos: PublicPhoto[];
  /** Be van-e kapcsolva az online (e-mailes) foglalás és véleményírás; ha nem, az időpontok csak tájékoztatók. */
  bookingEnabled: boolean;
  /** Hamis, ha a koordináta csak a település középpontja (a szolgáltató nem jelölte meg a pontos helyet). */
  locationPrecise: boolean;
}

export interface PublicCategory {
  id: string;
  name: string;
}

/** Szabad időpont a szakember adatlapján (`GET /api/providers/{id}/availability`). */
export interface AvailableSlot {
  id: string;
  serviceId: string;
  localStartsAt: string;
  localEndsAt: string;
}

/** Ütközéskor felkínált alternatív időpont (problem+json `alternatives`). */
export interface AlternativeSlot {
  id: string;
  serviceId: string;
  startsAt: string;
  endsAt: string;
}

/** Ajánlott rendelő a legkorábbi legfeljebb 3 szabad időponttal (spec 013). */
export interface NearbyProviderRecommendation {
  providerId: string;
  providerName: string;
  address: string | null;
  distanceKm: number;
  /** A feltételeknek megfelelő összes szabad időpont száma (legalább a slots hossza). */
  totalSlots: number;
  slots: RecommendedSlot[];
}

export interface RecommendedSlot {
  slotId: string;
  serviceId: string;
  serviceName: string;
  startsAt: string;
}

export interface SettlementSuggestion {
  id: number;
  label: string;
}

export interface GuestBooking {
  id: string;
  status: BookingStatus;
  statusLabel: string;
  provider: { id: string; name: string; address: string | null };
  service: { id: string; name: string; durationMinutes: number | null };
  startsAt: string;
  endsAt: string;
  previousStartsAt: string | null;
  confirmationExpiresAt: string | null;
  guestName: string;
  guestEmail: string;
  cancellable: boolean;
  reschedulable: boolean;
}

export interface BookingRequestAccepted {
  bookingId: string;
  status: BookingStatus;
  confirmationExpiresAt: string | null;
  holdMinutes: number;
}

export interface ConfirmedBooking {
  booking: GuestBooking;
  manageToken: string;
}

export interface PublicReview {
  nickname: string;
  rating: number;
  body: string;
  publishedAt: string;
}

export interface ReviewList {
  average: number | null;
  total: number;
  reviews: PublicReview[];
}

export interface ConfirmedReview {
  providerId: string;
  status: string;
}

export type ApiErrorType =
  | 'validation'
  | 'not-found'
  | 'conflict'
  | 'too-many-requests'
  | 'unavailable'
  | 'unauthorized'
  | 'forbidden'
  | 'internal'
  | 'network';

/** Egységes kliensoldali hiba: a problem+json válaszból vagy hálózati hibából. */
export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly type: ApiErrorType,
    readonly title: string,
    readonly detail: string,
    readonly fieldErrors: Record<string, string> = {},
    readonly alternatives: AlternativeSlot[] = [],
  ) {
    super(detail);
    this.name = 'ApiError';
  }
}
