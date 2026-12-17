/** Közös naptárlogika a dátumválasztóhoz és az időpontnaptárhoz (hétfői hétkezdés, magyar nevek). */

export const MONTHS = [
  'január', 'február', 'március', 'április', 'május', 'június',
  'július', 'augusztus', 'szeptember', 'október', 'november', 'december',
];
export const WEEKDAYS_SHORT = ['H', 'K', 'Sze', 'Cs', 'P', 'Szo', 'V'];
const WEEKDAYS_LONG = ['vasárnap', 'hétfő', 'kedd', 'szerda', 'csütörtök', 'péntek', 'szombat'];

export interface YearMonth {
  year: number;
  month: number; // 1–12
}

/** A hónap napjai hétfői hétkezdéssel; a hónap előtti üres helyek `null`-ok. */
export function monthGrid({ year, month }: YearMonth): (number | null)[] {
  const first = new Date(Date.UTC(year, month - 1, 1)).getUTCDay(); // 0 = vasárnap
  const leading = (first + 6) % 7;
  const days = new Date(Date.UTC(year, month, 0)).getUTCDate();
  return [...Array(leading).fill(null), ...Array.from({ length: days }, (_, index) => index + 1)];
}

export function shiftMonth({ year, month }: YearMonth, delta: number): YearMonth {
  const index = year * 12 + (month - 1) + delta;
  return { year: Math.floor(index / 12), month: (index % 12) + 1 };
}

export function compareMonths(a: YearMonth, b: YearMonth): number {
  return a.year * 12 + a.month - (b.year * 12 + b.month);
}

/** `yyyy-MM-dd` → hónap */
export function monthOf(isoDay: string): YearMonth {
  return { year: Number(isoDay.slice(0, 4)), month: Number(isoDay.slice(5, 7)) };
}

/** pl. „2027. február” */
export function monthTitle({ year, month }: YearMonth): string {
  return `${year}. ${MONTHS[month - 1]}`;
}

/** `yyyy-MM-dd` → pl. „2027. február 3., szerda” */
export function dayTitle(isoDay: string): string {
  const { year, month } = monthOf(isoDay);
  const day = Number(isoDay.slice(8, 10));
  const weekday = WEEKDAYS_LONG[new Date(Date.UTC(year, month - 1, day)).getUTCDay()];
  return `${year}. ${MONTHS[month - 1]} ${day}., ${weekday}`;
}
