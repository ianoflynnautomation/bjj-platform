export const account = {
  documentTitle: 'My account | BJJ Éire',
  accountLink: 'My account',
  signIn: {
    heading: 'Sign in to your account',
    message:
      'Enter your email address and we send a code to it. Enter the code to sign in: there is no password. New here? Your account is created the first time you sign in, and your details, competition sign-ups and orders are kept in one place.',
    localMessage:
      'Local development: sign in by typing any email address. No Microsoft account is used.',
    localEmailLabel: 'Email (local sign-in)',
    localEmailInvalid: 'Enter an email address.',
    button: 'Sign in or create an account',
    checking: 'Checking your sign-in...',
    failed: 'Sign-in did not complete. Please try again.',
  },
  profile: {
    heading: 'My details',
    createHeading: 'Create your account',
    intro:
      'Only you and the organiser can see your account. Your name, academy and affiliation are shown publicly only when you enter a competition.',
    loadFailed: 'Failed to load your account. Please try again.',
    incomplete:
      'Your competitor details are missing something a competition sign-up needs: nationality, gender and belt.',
    competitorDetailsLater:
      'You will be asked for your competitor details when you first sign up for a competition.',
    submit: 'Save',
    saving: 'Saving...',
    saved: 'Saved.',
    emailLabel: 'Signed in as',
  },
  form: {
    detailsHeading: 'Your details',
    competitorHeading: 'Competitor details',
    competitorHint: 'Only a competition sign-up needs these.',
    firstName: 'First name',
    middleName: 'Middle name (optional)',
    lastName: 'Last name',
    nationality: 'Nationality',
    nationalityPlaceholder: 'Choose a country',
    dateOfBirth: 'Date of birth',
    gender: 'Gender',
    belt: 'Belt',
    choose: 'Choose...',
    teamHeading: 'Academy and affiliation',
    academy: 'Academy',
    academyDirectory: 'My academy is in the BJJ Éire gym directory',
    academyTyped: 'My academy is not listed',
    academyNone: 'No academy',
    academySearch: 'Search the gym directory',
    academySearchPlaceholder: 'Start typing a gym name',
    academySearchEmpty:
      'No gym matches. Choose "My academy is not listed" to type its name.',
    academyLoadFailed:
      'The gym directory could not be loaded. Type your academy name instead.',
    academySelected: 'Selected',
    academyChange: 'Change',
    academyName: 'Academy name',
    affiliation: 'Affiliation (optional)',
    affiliationHint:
      'The wider team your academy belongs to, if any. Points are also ranked per affiliation.',
    contactHeading: 'Contact details (optional)',
    contactHint: 'Used only by the organiser to reach you.',
    phone: 'Phone',
    street: 'Street',
    postcode: 'Postcode',
    city: 'City',
    region: 'County or state',
    country: 'Country of residence',
  },
  validation: {
    firstNameRequired: 'Enter your first name.',
    lastNameRequired: 'Enter your last name.',
    nameTooLong: 'Names can be at most 60 characters.',
    nationalityRequired: 'Choose your nationality.',
    dateOfBirthRequired: 'Enter your date of birth.',
    dateOfBirthPast: 'Your date of birth must be in the past.',
    genderRequired: 'Choose your gender.',
    beltRequired: 'Choose your belt.',
    academyGymRequired: 'Choose your gym from the directory.',
    academyNameRequired: 'Type your academy name.',
    teamTooLong: 'Academy and affiliation names can be at most 80 characters.',
    phoneInvalid:
      'Enter a phone number using digits, spaces, brackets or hyphens.',
    addressTooLong: 'This address line is too long.',
  },
  history: {
    heading: 'My medals',
    gold: 'Gold',
    silver: 'Silver',
    bronze: 'Bronze',
    competitionsHeading: 'Competitions entered',
    empty:
      'You have not entered a competition yet. Your medals will appear here.',
    loadFailed: 'Failed to load your medals.',
  },
  account: {
    heading: 'Account',
    signOut: 'Sign out',
    exportData: 'Download my data',
    exporting: 'Preparing your data...',
    exportFailed: 'Your data could not be downloaded. Please try again.',
    exportTooMany:
      'You have downloaded your data several times in the last hour. Please try again later.',
    delete: 'Delete my account',
    deleteWarning:
      'This removes your account and your sign-in. It cannot be undone. Results you have won stay on past podiums without your name.',
    deleteErased:
      'Your account, your details and your competitor details are erased now.',
    deleteOrdersKept:
      'Your merch orders are kept for six years after payment, because the law requires us to keep accounting records. They will no longer be linked to you.',
    deleteOrdersNeverReturn:
      'Kept orders will not come back if you make a new account, even with the same email address.',
    deleteOrdersStillSent:
      'Any order not yet dispatched will still be sent to you, and we will still email you about it.',
    deleteConfirm: 'Yes, delete my account',
    deleteCancel: 'Keep my account',
    deleting: 'Deleting...',
    deleteFailed: 'Your account could not be deleted. Please try again.',
    hasActiveRegistration:
      'You have a sign-up that is awaiting payment or confirmed. Cancel it before deleting your account.',
  },
  tabs: {
    label: 'My account',
    details: 'Details',
    signUps: 'Sign-ups',
    orders: 'Orders',
  },
  orders: {
    documentTitle: 'My orders | BJJ Éire',
    heading: 'My orders',
    empty:
      'You have no merch orders yet. Orders you place while signed in, or as a guest with your account email, appear here.',
    unverifiedEmail:
      'Your sign-in did not confirm your email address, so orders you placed without signing in are not shown here. Sign out, then sign in again with your email address to see them.',
    loadFailed: 'Your orders could not be loaded.',
    placedOn: (date: string): string => `Placed ${date}`,
    itemCount: (count: number): string =>
      count === 1 ? '1 item' : `${count} items`,
    view: (number: string): string => `View order ${number}`,
  },
  competitorStep: {
    heading: 'Your competitor details',
    intro:
      'A competition sign-up needs a few details about you. They are kept in your account, so you only give them once.',
    submit: 'Save and continue',
  },
  errors: {
    generic: 'Something went wrong. Please try again.',
    signedOut:
      'Your sign-in is no longer accepted. Sign out and sign in again. If you deleted your account, it cannot be used again.',
  },
} as const
