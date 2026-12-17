import { parseAppLink, routeFor } from '@/domain/links';

const ID = '3f2b9a1e-4c6d-4e8f-9a0b-1c2d3e4f5a6b';

describe('parseAppLink', () => {
  it('accepts web, app-scheme and dev links for the three email routes', () => {
    expect(parseAppLink(`https://booking.example.hu/bookings/confirm?id=${ID}&token=abc_DEF-1`)).toEqual({
      kind: 'booking-confirm',
      id: ID,
      token: 'abc_DEF-1',
    });
    expect(parseAppLink(`  idopontfoglalo://bookings/manage?id=${ID}&token=t0k3n  `)?.kind).toBe('booking-manage');
    expect(parseAppLink(`http://localhost:8081/reviews/confirm?id=${ID}&token=x`)?.kind).toBe('review-confirm');
    expect(parseAppLink(`/bookings/manage?token=x&id=${ID}`)?.id).toBe(ID);
  });

  it('rejects other paths, missing or malformed parameters', () => {
    expect(parseAppLink('https://booking.example.hu/bookings/manage')).toBeNull();
    expect(parseAppLink(`https://booking.example.hu/providers/x?id=${ID}&token=x`)).toBeNull();
    expect(parseAppLink('https://booking.example.hu/bookings/manage?id=nem-uuid&token=x')).toBeNull();
    expect(parseAppLink(`https://booking.example.hu/bookings/manage?id=${ID}&token=`)).toBeNull();
    expect(parseAppLink(`https://booking.example.hu/bookings/manage?id=${ID}&token=<script>`)).toBeNull();
    expect(parseAppLink('valami szöveg')).toBeNull();
  });

  it('maps a link to the in-app route with the same path', () => {
    expect(routeFor({ kind: 'booking-manage', id: ID, token: 't' })).toEqual({
      pathname: '/bookings/manage',
      params: { id: ID, token: 't' },
    });
  });
});
