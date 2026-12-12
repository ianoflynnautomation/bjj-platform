// The owner's payment accounts and the platform fee (spec 007 slice 6, #9120, #9123, #9125).
export const payments = {
  documentTitle: 'Payments | {orgName}',
  heading: 'Payments',
  intro:
    'Sign-ups and orders are paid straight into your own Stripe account. Refunds come from the account that took the payment.',
  signInMessage: 'Sign in with your staff passkey to manage payments.',
  loadFailed: 'The payment settings could not be loaded.',
  fee: {
    label: 'Platform fee',
    hint: 'Taken on every payment, the same for every organisation.',
  },
  mode: {
    label: 'Paid into',
    CENTRAL: 'One central account',
    PER_LOCATION: 'An account for each location',
  },
  central: {
    heading: 'Central account',
    hint: 'Used while you are paid into one central account.',
  },
  locations: {
    heading: 'Location accounts',
    hint: 'Used while each location is paid into its own account.',
    closedSuffix: 'closed',
  },
  states: {
    NOT_CONNECTED: 'Not connected',
    PENDING: 'Waiting for Stripe',
    CONNECTED: 'Connected',
  },
  connect: 'Connect with Stripe',
  resume: 'Continue with Stripe',
  connecting: 'Opening Stripe…',
  blocked:
    'Nothing can be sold at {location} until its payment account is connected.',
  beforeConnection:
    'Until you connect your central account, payments are taken on the platform account, as before.',
  switch: {
    heading: 'Change where you are paid',
    toCentral: 'Pay everything into the central account',
    toPerLocation: 'Pay each location into its own account',
    confirm:
      'I understand that new sales go to the other accounts. Payments already taken stay with the account that received them.',
    blockedWarning:
      'These locations have no connected account and will sell nothing after the switch: {locations}.',
    submit: 'Switch',
    saving: 'Switching…',
    saved: 'Payment accounts switched.',
  },
  errors: {
    generic: 'That did not work. Try again.',
    notStripe: 'Stripe sent back an address that is not its own. Try again.',
  },
} as const
