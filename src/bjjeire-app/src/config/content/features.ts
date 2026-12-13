// The owner's feature switches (spec 010 slice 1, #9200).
const rows = {
  Members: {
    name: 'Members and plans',
    description: 'Members, their plans and who pays for a family.',
  },
  Timetable: {
    name: 'Timetable',
    description: 'Classes and the weekly timetable.',
  },
  Attendance: {
    name: 'Attendance',
    description: 'Check-in, the roll and each member’s attendance.',
  },
  BeltTracking: {
    name: 'Belt tracking',
    description: 'Ranks, stripes and what is left for the next one.',
  },
  Billing: {
    name: 'Billing',
    description: 'Invoices, card and bank payments, receipts and refunds.',
  },
  Booking: {
    name: 'Booking',
    description: 'Class places, waitlists, private lessons and trials.',
  },
  PointOfSale: {
    name: 'Point of sale',
    description: 'Sales at the front desk, by card or recorded as cash.',
  },
  FacilityAccess: {
    name: 'Facility access',
    description: 'Who may come in, from their membership.',
  },
  MemberApp: {
    name: 'Mobile app',
    description: 'Check-in, bookings and progress on the member’s phone.',
  },
  Dashboard: {
    name: 'Dashboard',
    description: 'One screen for where your gym stands today.',
  },
  Reporting: {
    name: 'Reporting',
    description:
      'Revenue, retention and attendance, the answers you actually ask for.',
  },
  AttendanceAnalytics: {
    name: 'Attendance analytics',
    description: 'Peak hours, class trends, and which sessions fill.',
  },
  RevenueForecasting: {
    name: 'Revenue forecasting',
    description: 'Where income lands by year-end, from real billing.',
  },
  MemberInsights: {
    name: 'Member insights',
    description: 'Who is thriving and who is drifting before they cancel.',
  },
} as const

export type FeatureRowKey = keyof typeof rows

export const featuresAdmin = {
  documentTitle: 'Features | {orgName}',
  heading: 'Features',
  intro:
    'Choose which Gym and Insights features this organisation uses. Switching one off keeps its data.',
  signInMessage:
    'Sign in as an owner to choose which features this organisation uses.',
  groups: {
    gym: 'Gym',
    insights: 'Insights',
  },
  included: 'Included in your plan',
  notIncluded: 'Not included in your plan',
  onEverywhere: 'On for every location',
  onChosen: 'On at chosen locations',
  off: 'Off',
  needsLabel: 'Needs',
  needsNone: 'None',
  followsMembers: 'On with Members and plans.',
  switchOn: 'Switch on {name}',
  switchOff: 'Switch off {name}',
  chooseLocations: 'Choose locations',
  saveLocations: 'Save locations',
  locationsHint: 'Choose at least one open location.',
  locationsFailed: 'Locations could not be loaded.',
  readOnly: 'Read-only until the plan includes it again.',
  saveFailed: 'This change could not be saved.',
  presets: {
    label: 'Presets',
    essentials: 'Essentials',
    complete: 'Complete',
    essentialsHint:
      'Members, plans, the timetable, attendance, belt tracking and the dashboard.',
    completeHint: 'Every feature this plan includes.',
  },
  changeList: {
    heading: 'These features will change',
    confirm: 'Apply these changes',
    cancel: 'Cancel',
    empty: 'Nothing changes.',
    gym: 'Members, plans and the timetable',
  },
  needsOffer: {
    heading: 'This feature needs others switched on first',
    confirm: 'Switch those on as well',
    cancel: 'Leave it unchanged',
  },
  impact: {
    heading: 'Switching this off keeps the data and stops this',
    confirm: 'Switch off anyway',
    cancel: 'Keep it on',
  },
  loadFailed: 'Features could not be loaded.',
  rows,
} as const

const rowKeys = new Set<string>(Object.keys(rows))

function isFeatureRow(feature: string): feature is FeatureRowKey {
  return rowKeys.has(feature)
}

/** The name shown for a catalogue row. An unknown key is shown as itself. */
export function featureName(feature: string): string {
  if (feature === 'Gym') {
    return featuresAdmin.changeList.gym
  }
  if (isFeatureRow(feature)) {
    return rows[feature].name
  }
  return feature
}

/** The one-line description for a catalogue row. */
export function featureDescription(feature: string): string {
  if (isFeatureRow(feature)) {
    return rows[feature].description
  }
  return ''
}
