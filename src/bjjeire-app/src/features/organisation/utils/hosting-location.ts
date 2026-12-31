export const IRISH_TIME_ZONE = 'Europe/Dublin'

interface HostingChoice {
  id: string
  state: string
  timeZone: string
}

/**
 * The location a new competition or product is filed under. A choice the
 * organiser already made wins. With exactly one open location, that one is
 * used so a single-site organisation does not have to pick it each time.
 */
export function chosenLocationId(
  selected: string,
  locations: readonly HostingChoice[]
): string {
  if (selected !== '') {
    return selected
  }
  const open = locations.filter(location => location.state === 'OPEN')
  return open.length === 1 ? open[0].id : ''
}

/** The zone dates at `locationId` are read in. A missing location stays Irish. */
export function zoneFor(
  locationId: string,
  locations: readonly HostingChoice[]
): string {
  return (
    locations.find(location => location.id === locationId)?.timeZone ??
    IRISH_TIME_ZONE
  )
}

/** The currency prices at `locationId` are in: the location's, else the record's own, else euro. */
export function currencyFor(
  locationId: string,
  locations: readonly { id: string; currency: string }[],
  recorded = 'EUR'
): string {
  return (
    locations.find(location => location.id === locationId)?.currency ?? recorded
  )
}
