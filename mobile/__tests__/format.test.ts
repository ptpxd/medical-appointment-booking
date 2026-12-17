import { dayKey, formatDecimal, formatTime, groupByDay, parseInstant, toIsoDate } from '@/domain/format';

describe('format', () => {
  it('shows times in Hungarian time regardless of the offset sent', () => {
    // 23:30 UTC télen = 00:30 Budapesten, másnap.
    expect(formatTime('2027-01-14T23:30:00Z')).toBe('00:30');
    expect(dayKey('2027-01-14T23:30:00Z')).toBe('2027-01-15');
    expect(formatTime('2027-07-01T09:00:00+02:00')).toBe('09:00');
  });

  it('accepts a zone-id suffix from the server', () => {
    expect(parseInstant('2027-01-15T09:00:00+01:00[Europe/Budapest]').toISOString()).toBe('2027-01-15T08:00:00.000Z');
  });

  it('groups slots by Hungarian calendar day in chronological order', () => {
    const groups = groupByDay(
      [
        { id: 'c', startsAt: '2027-01-16T08:00:00+01:00' },
        { id: 'a', startsAt: '2027-01-15T09:00:00+01:00' },
        { id: 'b', startsAt: '2027-01-15T08:00:00+01:00' },
      ],
      (slot) => slot.startsAt,
    );
    expect(groups.map((group) => group.key)).toEqual(['2027-01-15', '2027-01-16']);
    expect(groups[0].items.map((slot) => slot.id)).toEqual(['b', 'a']);
    expect(groups[0].label).toContain('január');
  });

  it('formats dates and decimals the Hungarian way', () => {
    expect(toIsoDate({ year: 2027, month: 2, day: 3 })).toBe('2027-02-03');
    expect(formatDecimal(4.25)).toMatch(/^4,[23]$/);
  });
});
