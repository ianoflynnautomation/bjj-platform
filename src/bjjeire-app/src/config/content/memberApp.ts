// The members' phone app (spec 010 slice S8, #9270 to #9273).
export const memberApp = {
  home: {
    documentTitle: 'Today | {orgName}',
    today: 'Today',
    nextHeading: 'Next booking',
    noBooking: 'Nothing booked yet.',
    classFallback: 'Your class',
    codeHeading: 'Check-in code',
    codeUnavailable: 'Your check-in code is not available.',
    loadFailed: 'Today could not be loaded.',
  },
  nav: {
    label: 'Phone app',
    home: 'Today',
    timetable: 'Timetable',
    bookings: 'Bookings',
    membership: 'Membership',
    progress: 'Progress',
    billing: 'Billing',
    settings: 'Settings',
  },
  timetable: {
    documentTitle: 'Timetable | {orgName}',
    heading: 'Timetable',
    intro: 'Classes at the locations where you train.',
    empty: 'No classes this week.',
    loadFailed: 'The timetable could not be loaded.',
    notMember:
      'You are not a member here yet, so there is no timetable to show.',
  },
  membership: {
    documentTitle: 'Membership | {orgName}',
    heading: 'Membership',
    intro: 'The plan you train on.',
    empty: 'You have no membership here yet.',
    loadFailed: 'Your membership could not be loaded.',
    notMember: 'You are not a member here yet.',
    planUnknown: 'Your plan',
    nextBilling: 'Next billing',
    states: {
      active: 'Active',
      frozen: 'Frozen',
      cancelled: 'Cancelled',
      ended: 'Ended',
    },
    unknownState: 'Membership',
  },
  notifications: {
    heading: 'Notifications',
    intro:
      'Choose which notices to receive. A booking confirmation, a place opening from the waitlist, a payment that did not go through, and a promotion that was recorded.',
    emailFallback:
      'If this phone cannot take a notification, we send the same notice by email.',
    emailOnly: 'This phone will get these by email.',
    turnOn: 'Turn on notifications',
    kinds: {
      booking: 'Booking confirmed',
      waitlist: 'A place opened',
      payment: 'A payment did not go through',
      promotion: 'A promotion was recorded',
    },
    loadFailed: 'Your notification choices could not be loaded.',
    saveFailed: 'Your notification choices could not be saved. Try again.',
    notMember: 'You are not a member here yet, so there is nothing to notify.',
  },
  organisations: {
    heading: 'Organisations',
    intro:
      'You sign in once. Open another organisation to use its app. Install each one you train at.',
    current: (name: string): string => `You are at ${name}`,
    open: (name: string): string => `Open ${name}`,
    loadFailed: 'Your organisations could not be loaded.',
  },
  install: {
    add: 'Add to home screen',
    added: 'Added. Open it from your home screen.',
  },
} as const
