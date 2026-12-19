/** An ISO weekday (1 Monday to 7 Sunday) as its short name, e.g. Tue. 5 January 2026 was a Monday. */
export function weekdayName(
  weekday: number,
  style: 'short' | 'long' = 'short'
): string {
  return new Intl.DateTimeFormat('en-IE', {
    weekday: style,
    timeZone: 'UTC',
  }).format(new Date(Date.UTC(2026, 0, 4 + weekday, 12)))
}

/** An hour of the day as a clock time, e.g. 18:00. */
export function hourLabel(hour: number): string {
  return `${String(hour).padStart(2, '0')}:00`
}

/** The hours a heatmap shows: 06:00 to 22:00, widened to take in any hour that has check-ins. */
export function heatmapHours(hours: number[]): number[] {
  const first = Math.min(6, ...hours)
  const last = Math.max(22, ...hours)
  return Array.from({ length: last - first + 1 }, (_, index) => first + index)
}

/** How strongly a cell is shaded: 0 for none, then four steps of the busiest cell. */
export function shade(value: number, max: number): 0 | 1 | 2 | 3 | 4 {
  if (value <= 0 || max <= 0) {
    return 0
  }
  return Math.min(4, Math.ceil((value / max) * 4)) as 1 | 2 | 3 | 4
}
