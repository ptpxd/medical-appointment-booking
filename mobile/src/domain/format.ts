/** Minden időpont magyar idő szerint jelenik meg, a felhasználó eszközének időzónájától függetlenül. */
export const TIME_ZONE = 'Europe/Budapest';

/**
 * ISO-időpont → Date. A szerver ZonedDateTime-ja néha `[Europe/Budapest]` zónanévvel végződik; ezt levágjuk.
 */
export function parseInstant(value: string): Date {
  return new Date(value.replace(/\[[^\]]+\]$/, ''));
}

const dateTimeFormat = new Intl.DateTimeFormat('hu-HU', {
  timeZone: TIME_ZONE,
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
  hour: '2-digit',
  minute: '2-digit',
});

const dayFormat = new Intl.DateTimeFormat('hu-HU', {
  timeZone: TIME_ZONE,
  year: 'numeric',
  month: 'long',
  day: 'numeric',
  weekday: 'long',
});

const timeFormat = new Intl.DateTimeFormat('hu-HU', { timeZone: TIME_ZONE, hour: '2-digit', minute: '2-digit' });

const keyFormat = new Intl.DateTimeFormat('en-CA', {
  timeZone: TIME_ZONE,
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
});

/** pl. „2026. december 20., vasárnap 09:00” */
export function formatDateTime(value: string): string {
  return dateTimeFormat.format(parseInstant(value));
}

/** pl. „2026. december 20., vasárnap” */
export function formatDay(value: string): string {
  return dayFormat.format(parseInstant(value));
}

/** pl. „09:00” */
export function formatTime(value: string): string {
  return timeFormat.format(parseInstant(value));
}

/** Magyar naptári nap kulcsa (`yyyy-MM-dd`) egy időponthoz. */
export function dayKey(value: string): string {
  return keyFormat.format(parseInstant(value));
}

/** `yyyy-MM-dd` egy helyi (naptárban választott) dátumhoz. */
export function toIsoDate(date: { year: number; month: number; day: number }): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${date.year}-${pad(date.month)}-${pad(date.day)}`;
}

export interface DayGroup<T> {
  key: string;
  label: string;
  items: T[];
}

/** Időrendbe teszi és magyar naptári napok szerint csoportosítja az elemeket. */
export function groupByDay<T>(items: T[], startOf: (item: T) => string): DayGroup<T>[] {
  const sorted = [...items].sort((a, b) => parseInstant(startOf(a)).getTime() - parseInstant(startOf(b)).getTime());
  const groups: DayGroup<T>[] = [];
  for (const item of sorted) {
    const key = dayKey(startOf(item));
    const last = groups[groups.length - 1];
    if (last && last.key === key) last.items.push(item);
    else groups.push({ key, label: formatDay(startOf(item)), items: [item] });
  }
  return groups;
}

/** 4.25 → „4,3” (magyar tizedesvessző, egy tizedes). */
export function formatDecimal(value: number): string {
  return value.toLocaleString('hu-HU', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}
