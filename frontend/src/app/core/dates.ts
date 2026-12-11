/** Platform time zone (research §6). Dates are shown and picked in this zone. */
export const PLATFORM_TIME_ZONE = 'America/Santo_Domingo';

/** Today as YYYY-MM-DD in the platform time zone, regardless of the browser's zone. */
export function todayInPlatform(): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: PLATFORM_TIME_ZONE }).format(new Date());
}

/** "2026-12-07T10:00" → "10:00". */
export function timeOf(dateTime: string): string {
  return dateTime.substring(11, 16);
}

/** Adds days to a YYYY-MM-DD date. */
export function addDays(date: string, days: number): string {
  const d = new Date(`${date}T12:00:00Z`);
  d.setUTCDate(d.getUTCDate() + days);
  return d.toISOString().substring(0, 10);
}
