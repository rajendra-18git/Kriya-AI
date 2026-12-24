export function formatTimeInZone(iso: string, timeZone: string): string {
  try {
    return new Intl.DateTimeFormat('en-IN', {
      hour: '2-digit',
      minute: '2-digit',
      hour12: false,
      timeZone,
    }).format(new Date(iso));
  } catch {
    return iso.slice(11, 16);
  }
}

export function formatDateLong(dateStr?: string, timeZone?: string): string {
  const target = dateStr ? new Date(`${dateStr}T00:00:00`) : new Date();
  try {
    return new Intl.DateTimeFormat('en-IN', {
      weekday: 'long',
      month: 'long',
      day: 'numeric',
      year: 'numeric',
      ...(timeZone && !dateStr ? { timeZone } : {}),
    }).format(target);
  } catch {
    return target.toDateString();
  }
}

export function formatDuration(minutes: number): string {
  if (minutes < 60) return `${minutes}m`;
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return m === 0 ? `${h}h` : `${h}h ${m}m`;
}

export function todayIsoDate(timeZone = 'Asia/Kolkata'): string {
  try {
    const parts = new Intl.DateTimeFormat('en-CA', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      timeZone,
    }).formatToParts(new Date());
    const y = parts.find((p) => p.type === 'year')?.value;
    const m = parts.find((p) => p.type === 'month')?.value;
    const d = parts.find((p) => p.type === 'day')?.value;
    if (y && m && d) return `${y}-${m}-${d}`;
  } catch {
    // fallback below
  }
  return new Date().toISOString().slice(0, 10);
}

export function isoToLocalTimeInput(iso: string, timeZone: string): string {
  return formatTimeInZone(iso, timeZone);
}

export function localDateTimeToUtcIso(date: string, hhmm: string, timeZone: string): string {
  // Compute timezone offset for the given date cleanly using Intl
  const [hStr, mStr] = hhmm.split(':');
  const approx = new Date(`${date}T${hStr.padStart(2, '0')}:${mStr.padStart(2, '0')}:00Z`);
  const zonedStr = new Intl.DateTimeFormat('en-US', {
    timeZone,
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
    hour12: false,
  }).format(approx);
  const match = zonedStr.match(/(\d+)\/(\d+)\/(\d+),\s*(\d+):(\d+):(\d+)/);
  if (!match) return approx.toISOString();
  const [, mo, da, yr, hr, mi, sc] = match;
  const asUtc = Date.UTC(Number(yr), Number(mo) - 1, Number(da), Number(hr) % 24, Number(mi), Number(sc));
  const offsetMs = asUtc - approx.getTime();
  return new Date(approx.getTime() - offsetMs).toISOString();
}
