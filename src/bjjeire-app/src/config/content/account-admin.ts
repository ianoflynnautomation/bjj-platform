// The organiser's account tools (specs/features/accounts.md User Story 7).
export const accountAdmin = {
  documentTitle: 'Accounts | {orgName}',
  heading: 'Accounts',
  intro:
    'Answer a request to see or delete an account. Search by the whole email address the request came from.',
  signInMessage:
    'Sign in with the organiser account to look up and delete accounts.',
  search: {
    label: 'Email address',
    placeholder: 'name@example.com',
    submit: 'Find account',
    searching: 'Searching...',
    notFound:
      'No account has this email address. Check the whole address: a part of one finds nothing.',
    failed: 'The account could not be loaded. Please try again.',
  },
  details: {
    heading: 'Account',
    email: 'Email',
    name: 'Name',
    created: 'Created',
    lastSignIn: 'Last signed in',
    never: 'Not recorded',
    readOnly:
      'Only the account holder can change these details. You can delete the account on their request.',
  },
  competitor: {
    heading: 'Competitor details',
    none: 'No competitor details given.',
    notGiven: 'Not given',
    dateOfBirth: 'Date of birth',
    gender: 'Gender',
    belt: 'Belt',
    nationality: 'Nationality',
    academy: 'Academy',
    affiliation: 'Affiliation',
    phone: 'Phone',
    address: 'Address',
  },
  signUps: {
    heading: 'Competition sign-ups',
    none: 'No sign-ups.',
    unknownCompetition: 'Competition no longer listed',
    status: {
      AWAITING_PAYMENT: 'Awaiting payment',
      CONFIRMED: 'Confirmed',
      CANCELLED: 'Cancelled',
      EXPIRED: 'Expired',
    },
  },
  orders: {
    heading: 'Merch orders',
    none: 'No orders.',
    status: {
      AWAITING_PAYMENT: 'Awaiting payment',
      CONFIRMED: 'Paid, not dispatched',
      DISPATCHED: 'Dispatched',
      EXPIRED: 'Expired',
      REFUNDED: 'Refunded',
    },
  },
  delete: {
    button: 'Delete account',
    warning:
      'Delete this account? This is what happens when the holder deletes it themselves:',
    erased:
      'The account, its details, its competitor details and its sign-in are erased now.',
    ordersKept:
      'Its merch orders are kept for six years for accounting, linked to no account, and seen only by you.',
    ordersStillSent: 'Orders paid but not dispatched are still sent.',
    confirm: 'Delete the account',
    deleting: 'Deleting...',
    cancel: 'Keep the account',
    deleted: 'The account is deleted. Its orders are kept for accounting.',
    blocked:
      'This account has a competition sign-up that is awaiting payment or confirmed. Cancel the sign-up before deleting the account.',
    failed: 'The account could not be deleted. Please try again.',
  },
} as const
