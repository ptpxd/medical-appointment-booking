import { request, toApiError } from '@/api/client';
import { api } from '@/api/endpoints';
import { ApiError } from '@/api/types';

function respond(status: number, body: unknown) {
  return Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    text: () => Promise.resolve(body === undefined ? '' : JSON.stringify(body)),
  } as Response);
}

describe('api client', () => {
  const fetchMock = jest.fn();
  beforeEach(() => {
    fetchMock.mockReset();
    global.fetch = fetchMock as unknown as typeof fetch;
  });

  it('maps problem+json to typed errors with field errors and alternatives', () => {
    const error = toApiError(409, {
      type: 'urn:idopontfoglalo:problem:conflict',
      title: 'Ütközés',
      detail: 'Ez az időpont már nem foglalható.',
      alternatives: [{ id: 's', serviceId: 'x', startsAt: '2027-01-01T09:00:00+01:00', endsAt: '' }],
    });
    expect(error).toBeInstanceOf(ApiError);
    expect(error.type).toBe('conflict');
    expect(error.detail).toBe('Ez az időpont már nem foglalható.');
    expect(error.alternatives).toHaveLength(1);

    const invalid = toApiError(400, {
      type: 'urn:idopontfoglalo:problem:validation',
      errors: [{ field: 'guestName', message: 'Adja meg a nevét.' }],
    });
    expect(invalid.fieldErrors).toEqual({ guestName: 'Adja meg a nevét.' });
    expect(invalid.detail).toBe('A megadott adatok hiányosak vagy hibásak.');

    // Nem problem+json törzs: a státuszból.
    expect(toApiError(503, null).type).toBe('unavailable');
    expect(toApiError(429, 'x').type).toBe('too-many-requests');
  });

  it('reports network failures without pretending success', async () => {
    fetchMock.mockRejectedValueOnce(new TypeError('Failed to fetch'));
    await expect(request('/api/categories')).rejects.toMatchObject({ type: 'network', status: 0 });
  });

  it('sends the idempotency key and link token as headers, never in the URL', async () => {
    fetchMock.mockReturnValue(respond(202, { bookingId: 'b', status: 'PENDING_CONFIRMATION' }));
    await api.requestBooking(
      { availabilitySlotId: 's', guestName: 'Elek', guestEmail: 'e@example.test', privacyAccepted: true },
      'key-1',
    );
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toMatch(/\/api\/guest-bookings$/);
    expect(init.method).toBe('POST');
    expect(init.headers['Idempotency-Key']).toBe('key-1');
    expect(JSON.parse(init.body)).toMatchObject({ availabilitySlotId: 's', privacyAccepted: true });

    fetchMock.mockReturnValue(respond(200, {}));
    await api.booking('b1', 'secret-token');
    const [manageUrl, manageInit] = fetchMock.mock.calls[1];
    expect(manageUrl).not.toContain('secret-token');
    expect(manageInit.headers['X-Link-Token']).toBe('secret-token');
  });

  it('builds query strings without empty parameters', async () => {
    fetchMock.mockReturnValue(respond(200, []));
    await api.nearbyProviderRecommendations({ categoryId: 'c', settlement: '4024 Debrecen', from: undefined, to: '' });
    expect(fetchMock.mock.calls[0][0]).toMatch(/\/api\/recommendations\/nearby\/providers\?categoryId=c&settlement=4024%20Debrecen$/);
  });

  it('accepts empty 202 bodies', async () => {
    fetchMock.mockReturnValue(respond(202, undefined));
    await expect(api.requestManageLinks('e@example.test')).resolves.toBeNull();
  });
});
