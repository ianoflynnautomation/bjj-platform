// The organiser's one admin area (specs/features/admin.md).
export const admin = {
  documentTitle: 'Admin | {orgName}',
  heading: 'Admin',
  signInMessage: 'Sign in with the organiser account to manage {orgName}.',
  headerLink: 'Admin',
  signOut: 'Sign out',
  signingOut: 'Signing out...',
  signOutFailed: 'Sign-out did not finish. You are still signed in. Try again.',
  signOutIncomplete:
    'You are signed out of the admin area, but Microsoft did not confirm the sign-out. Close the browser to finish signing out on a shared computer.',
  tabs: {
    label: 'Admin',
    overview: 'Overview',
    competitions: 'Competitions',
    shop: 'Shop',
    accounts: 'Accounts',
    locations: 'Locations',
    dashboard: 'Dashboard',
  },
  overview: {
    heading: 'What needs doing',
    intro: 'Each count opens the list where you act on it.',
    loadFailed: 'This count could not be loaded.',
    retry: 'Try again',
    nothingToDo: 'Nothing to do',
    counts: {
      awaitingDispatch: 'Orders paid but not yet dispatched',
      unsettledRefunds: 'Refunds pending or failed',
      openForSignUp: 'Competitions open for sign-up',
      awaitingPayment: 'Sign-ups awaiting payment',
    },
  },
  awaitingPayment: {
    documentTitle: 'Sign-ups awaiting payment | {orgName}',
    heading: 'Sign-ups awaiting payment',
    intro:
      'Sign-ups in any competition whose entry fee has not been paid yet. An unpaid hold ends on its own.',
    ariaLabel: 'Sign-ups awaiting payment, across every competition',
    empty: 'No sign-up is awaiting payment.',
    loadFailed: 'Failed to load the sign-ups. Please try again.',
    nameColumn: 'Competitor',
    competitionColumn: 'Competition',
    divisionColumn: 'Division',
    amountColumn: 'Entry fee',
    startedColumn: 'Started',
    unknownCompetition: 'Open competition',
    paymentUnconfirmed: 'Paid in Stripe, not confirmed',
  },
  openFilter: {
    showing: 'Showing competitions open for sign-up.',
    showAll: 'Show every competition',
  },
} as const
