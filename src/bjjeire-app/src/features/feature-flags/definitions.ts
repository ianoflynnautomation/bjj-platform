// Single source of truth for every feature flag the SPA knows.
//
// Add a flag: append an entry here (fail-closed default), set `addedAt`, and
// add the same wire name to `com.bjjeire.api.web.FeatureFlag`. Removing a flag
// is a delete in both places. Consumers are typed against `FeatureFlagName`,
// so a dangling reference fails the build. Retire a flag once the feature is
// either always on or deleted; do not leave a permanent toggle for a finished
// rollout.

export interface FeatureFlagDefinition {
  /** Backend flag name as returned by /api/v1/featureflag. */
  readonly key: string
  /**
   * Default while the network resolution is pending or fails. Fail-closed
   * (`false`) is the safer default: a feature appears off rather than
   * leaks half-broken UI on an API outage.
   */
  readonly defaultValue: boolean
  /** Human-readable description; surfaces in devtools and audits. */
  readonly description: string
  /** ISO date the flag was introduced. Used to detect stale flags. */
  readonly addedAt: string
}

export const FEATURE_FLAGS = {
  Competitions: {
    key: 'Competitions',
    defaultValue: false,
    description:
      'BJJ Éire competitions: featured section on /competitions, /competitions/:slug pages and sign-ups (ADR-0013, ADR-0015). The account stays while this or Merch is on (ADR-0019).',
    addedAt: '2026-11-13',
  },
  Merch: {
    key: 'Merch',
    defaultValue: false,
    description:
      'BJJ Éire merch: featured section on /shop, product pages, basket, guest checkout and the shop admin (ADR-0016).',
    addedAt: '2026-11-18',
  },
  Gym: {
    key: 'Gym',
    defaultValue: false,
    description:
      'Members, plans and the timetable. On only where the owner switches the Gym module on (ADR-0032).',
    addedAt: '2026-12-13',
  },
  Attendance: {
    key: 'Attendance',
    defaultValue: false,
    description: 'Check-in, the roll and each member’s attendance.',
    addedAt: '2026-12-13',
  },
  BeltTracking: {
    key: 'BeltTracking',
    defaultValue: false,
    description: 'Ranks, stripes and what is left for the next one.',
    addedAt: '2026-12-13',
  },
  Billing: {
    key: 'Billing',
    defaultValue: false,
    description: 'Invoices, card and bank payments, receipts and refunds.',
    addedAt: '2026-12-13',
  },
  Booking: {
    key: 'Booking',
    defaultValue: false,
    description: 'Class places, waitlists, private lessons and trials.',
    addedAt: '2026-12-13',
  },
  PointOfSale: {
    key: 'PointOfSale',
    defaultValue: false,
    description: 'Sales at the front desk, by card or recorded as cash.',
    addedAt: '2026-12-13',
  },
  FacilityAccess: {
    key: 'FacilityAccess',
    defaultValue: false,
    description: 'Who may come in, from their membership.',
    addedAt: '2026-12-13',
  },
  MemberApp: {
    key: 'MemberApp',
    defaultValue: false,
    description: 'Check-in, bookings and progress on the member’s phone.',
    addedAt: '2026-12-13',
  },
  Dashboard: {
    key: 'Dashboard',
    defaultValue: false,
    description: 'One screen for where your gym stands today.',
    addedAt: '2026-12-13',
  },
  Reporting: {
    key: 'Reporting',
    defaultValue: false,
    description:
      'Revenue, retention and attendance, the answers you actually ask for.',
    addedAt: '2026-12-13',
  },
  AttendanceAnalytics: {
    key: 'AttendanceAnalytics',
    defaultValue: false,
    description: 'Peak hours, class trends, and which sessions fill.',
    addedAt: '2026-12-13',
  },
  RevenueForecasting: {
    key: 'RevenueForecasting',
    defaultValue: false,
    description: 'Where income lands by year-end, from real billing.',
    addedAt: '2026-12-13',
  },
  MemberInsights: {
    key: 'MemberInsights',
    defaultValue: false,
    description: 'Who is thriving and who is drifting before they cancel.',
    addedAt: '2026-12-13',
  },
} as const satisfies Record<string, FeatureFlagDefinition>

export type FeatureFlagName = keyof typeof FEATURE_FLAGS

export type FeatureFlagsMap = Readonly<Record<FeatureFlagName, boolean>>

export const FEATURE_FLAG_NAMES = Object.keys(
  FEATURE_FLAGS
) as readonly FeatureFlagName[]

export const DEFAULT_FLAGS: FeatureFlagsMap = Object.fromEntries(
  FEATURE_FLAG_NAMES.map(name => [name, FEATURE_FLAGS[name].defaultValue])
) as FeatureFlagsMap
