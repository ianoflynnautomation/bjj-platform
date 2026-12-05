import { describe, it, expect } from 'vitest'
import {
  dublinLocalToIso,
  dublinToday,
  endOfDublinDayIso,
  endOfZonedDayIso,
  formatDublinDateTime,
  formatInTimeZone,
  isoToDublinLocal,
  localToIso,
} from '../dublin-time'

describe('dublin-time', () => {
  it('given a summer instant, when it is formatted, then it reads as Irish summer time', () => {
    expect(formatDublinDateTime('2026-06-01T09:00:00Z')).toBe(
      '1 June 2026, 10:00'
    )
  })

  it('given a winter instant, when it is formatted, then it reads as GMT', () => {
    expect(formatDublinDateTime('2026-01-15T09:05:00Z')).toBe(
      '15 January 2026, 09:05'
    )
  })

  it('given text that is not a date, when it is formatted, then an empty string is returned', () => {
    expect(formatDublinDateTime('not a date')).toBe('')
    expect(formatDublinDateTime(undefined)).toBe('')
  })

  it.each([
    ['2026-06-01T10:00', '2026-06-01T09:00:00.000Z'],
    ['2026-01-15T09:05', '2026-01-15T09:05:00.000Z'],
    // The hour after the clocks go forward on 29 March 2026.
    ['2026-03-29T02:30', '2026-03-29T01:30:00.000Z'],
    ['2026-10-25T12:00', '2026-10-25T12:00:00.000Z'],
  ])(
    'given %s on an Irish clock, when it is converted, then the instant is %s',
    (local, iso) => {
      expect(dublinLocalToIso(local)).toBe(iso)
    }
  )

  it('given an instant, when it is shown in a date-time field, then it is the Irish wall-clock time', () => {
    expect(isoToDublinLocal('2026-06-01T09:00:00Z')).toBe('2026-06-01T10:00')
    expect(isoToDublinLocal('2026-01-15T09:05:00Z')).toBe('2026-01-15T09:05')
  })

  it('given a value from a date-time field, when it goes to the API and back, then it is unchanged', () => {
    for (const local of ['2026-06-20T21:00', '2026-12-31T23:59']) {
      expect(isoToDublinLocal(dublinLocalToIso(local) ?? '')).toBe(local)
    }
  })

  it('given an incomplete field value, when it is converted, then nothing is returned', () => {
    expect(dublinLocalToIso('')).toBeNull()
    expect(dublinLocalToIso('2026-06-01')).toBeNull()
    expect(isoToDublinLocal('')).toBe('')
  })

  it('given a competition day, when its end is worked out, then it is midnight Irish time after that day', () => {
    expect(endOfDublinDayIso('2026-06-27')).toBe('2026-06-27T23:00:00.000Z')
    expect(endOfDublinDayIso('2026-12-05')).toBe('2026-12-06T00:00:00.000Z')
    expect(endOfDublinDayIso('')).toBeNull()
  })
})

describe('a location outside Ireland', () => {
  // #9111: 20:00 UTC on 20 June is 16:00 in New York (EDT, UTC-4) and 21:00 in Ireland.
  it('given an instant, when it is shown in New York, then the clock is that zone', () => {
    expect(formatInTimeZone('2026-06-20T20:00:00Z', 'America/New_York')).toBe(
      '20 June 2026, 16:00'
    )
    expect(formatInTimeZone('2026-06-20T20:00:00Z', null)).toBe(
      '20 June 2026, 21:00'
    )
  })

  it('given a wall-clock time in New York, when it is stored, then it is the matching UTC instant', () => {
    expect(localToIso('2026-06-15T23:00', 'America/New_York')).toBe(
      '2026-06-16T03:00:00.000Z'
    )
    expect(endOfZonedDayIso('2026-06-15', 'America/New_York')).toBe(
      '2026-06-16T04:00:00.000Z'
    )
  })
})

describe('dublinToday', () => {
  it('given an instant just after midnight in Ireland in summer, when today is asked, then it is the Irish date, not the UTC one', () => {
    expect(dublinToday(new Date('2026-06-26T23:30:00Z'))).toBe('2026-06-27')
  })

  it('given an instant in winter, when today is asked, then Irish time equals UTC', () => {
    expect(dublinToday(new Date('2026-11-15T23:30:00Z'))).toBe('2026-11-15')
  })
})
