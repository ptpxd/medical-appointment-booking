import { request } from './client';
import type {
  AvailableSlot,
  BookingRequestAccepted,
  ConfirmedBooking,
  ConfirmedReview,
  GuestBooking,
  NearbyProviderRecommendation,
  PublicCategory,
  PublicProvider,
  ReviewList,
  SettlementSuggestion,
} from './types';

/** A levélben kapott jelsor fejlécben megy, nem az URL-ben (spec 009). */
const linkToken = (token: string) => ({ 'X-Link-Token': token });

export const api = {
  categories: () => request<PublicCategory[]>('/api/categories'),

  searchProviders: (q: string, categoryId?: string) =>
    request<PublicProvider[]>('/api/providers', { query: { q: q.trim(), categoryId } }),

  provider: (id: string) => request<PublicProvider>(`/api/providers/${encodeURIComponent(id)}`),

  availability: (providerId: string, serviceId: string) =>
    request<AvailableSlot[]>(`/api/providers/${encodeURIComponent(providerId)}/availability`, { query: { serviceId } }),

  reviews: (providerId: string) => request<ReviewList>(`/api/providers/${encodeURIComponent(providerId)}/reviews`),

  submitReview: (providerId: string, review: { nickname: string; rating: number; body: string; email: string }) =>
    request<void>(`/api/providers/${encodeURIComponent(providerId)}/reviews`, { method: 'POST', body: review }),

  confirmReview: (reviewId: string, token: string) =>
    request<ConfirmedReview>(`/api/reviews/${encodeURIComponent(reviewId)}/confirm`, {
      method: 'POST',
      headers: linkToken(token),
    }),

  settlements: (q: string) => request<SettlementSuggestion[]>('/api/settlements', { query: { q } }),

  nearbyProviderRecommendations: (query: { categoryId?: string; settlement: string; from?: string; to?: string }) =>
    request<NearbyProviderRecommendation[]>('/api/recommendations/nearby/providers', { query }),

  requestBooking: (
    booking: { availabilitySlotId: string; guestName: string; guestEmail: string; privacyAccepted: boolean },
    idempotencyKey: string,
  ) =>
    request<BookingRequestAccepted>('/api/guest-bookings', {
      method: 'POST',
      body: booking,
      headers: { 'Idempotency-Key': idempotencyKey },
    }),

  confirmBooking: (bookingId: string, token: string) =>
    request<ConfirmedBooking>(`/api/guest-bookings/${encodeURIComponent(bookingId)}/confirm`, {
      method: 'POST',
      headers: linkToken(token),
    }),

  booking: (bookingId: string, token: string) =>
    request<GuestBooking>(`/api/guest-bookings/${encodeURIComponent(bookingId)}`, { headers: linkToken(token) }),

  cancelBooking: (bookingId: string, token: string) =>
    request<GuestBooking>(`/api/guest-bookings/${encodeURIComponent(bookingId)}`, {
      method: 'DELETE',
      headers: linkToken(token),
    }),

  rescheduleBooking: (bookingId: string, token: string, availabilitySlotId: string) =>
    request<GuestBooking>(`/api/guest-bookings/${encodeURIComponent(bookingId)}/reschedule`, {
      method: 'POST',
      headers: linkToken(token),
      body: { availabilitySlotId },
    }),

  requestManageLinks: (email: string) =>
    request<void>('/api/guest-bookings/manage-links', { method: 'POST', body: { email: email.trim() } }),
};
