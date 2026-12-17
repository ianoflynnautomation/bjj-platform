// Members, plans and the timetable (spec 010 slice S2).
export const gym = {
  members: {
    documentTitle: 'Members | {orgName}',
    signInMessage: 'Sign in with your staff passkey to manage members.',
    heading: 'Members',
    intro:
      'People who train here. Unpaid shows who still has a hand-recorded payment to make.',
    empty: 'No members yet.',
    loadFailed: 'Members could not be loaded.',
    unpaid: 'Unpaid',
    all: 'All members',
    listLabel: 'Members',
  },
  member: {
    documentTitle: 'Member | {orgName}',
    signInMessage: 'Sign in with your staff passkey to manage this member.',
    back: 'All members',
    loadFailed: 'This member could not be loaded.',
    stateLabel: 'State',
    payment: {
      heading: 'Record a payment',
      intro:
        'Billing is off here, so record the money by hand. No card is taken.',
      amount: 'Amount',
      amountHint: 'Minor units, such as cents.',
      date: 'Date paid',
      method: 'Method',
      methodPlaceholder: 'Choose a method',
      methods: {
        cash: 'Cash',
        bankTransfer: 'Bank transfer',
        other: 'Other',
      },
      submit: 'Record payment',
      recording: 'Recording payment...',
      recorded: 'Payment recorded.',
      invalid: 'Enter an amount, a date and a method.',
      failed: 'The payment could not be recorded.',
    },
  },
  plans: {
    documentTitle: 'Plans | {orgName}',
    signInMessage: 'Sign in with your staff passkey to manage plans.',
    heading: 'Plans',
    intro: 'Membership plans and the price at each location.',
    empty: 'No plans yet.',
    loadFailed: 'Plans could not be loaded.',
    listLabel: 'Plans',
  },
  timetable: {
    documentTitle: 'Timetable | {orgName}',
    signInMessage: 'Sign in with your staff passkey to manage the timetable.',
    heading: 'Timetable',
    intro: 'Classes and the sessions in the coming weeks.',
    empty: 'No classes yet.',
    loadFailed: 'The timetable could not be loaded.',
    classesLabel: 'Classes',
    sessionsHeading: 'Sessions',
    sessionsEmpty: 'No sessions in the coming weeks.',
    sessionsLabel: 'Sessions',
  },
  // Belt tracking (spec 010 slice S4).
  belts: {
    documentTitle: 'Belts | {orgName}',
    signInMessage: 'Sign in with your staff passkey to set up belts.',
    heading: 'Belts',
    intro:
      'The ranks your organisation awards, and the locations that use each system. A change applies to future promotions.',
    loadFailed: 'Belt systems could not be loaded.',
    systemName: 'System name',
    rankName: (rank: string) => `${rank} name`,
    rankColour: (rank: string) => `${rank} colour`,
    rankStripes: (rank: string) => `${rank} stripes`,
    locationsLabel: 'Used at',
    save: 'Save system',
    saving: 'Saving...',
    saved: 'System saved.',
    saveFailed:
      'The system could not be saved. Reload it: someone may have changed it, or a member holds a rank you removed.',
    requirements: {
      heading: 'Requirements',
      empty: 'No requirements set. Nobody appears on the readiness list.',
      step: 'Step',
      minClasses: 'Classes since last promotion',
      minWeeksAtRank: 'Weeks since last promotion',
      minAge: 'Minimum age',
      save: 'Set requirement',
      saved: 'Requirement saved.',
      saveFailed: 'The requirement could not be saved.',
    },
  },
  readiness: {
    documentTitle: 'Readiness | {orgName}',
    signInMessage: 'Sign in with your staff passkey to see who is ready.',
    heading: 'Ready for promotion',
    intro:
      'Members who meet every requirement for their next stripe or belt. Nothing is awarded until you record it.',
    empty: 'Nobody is ready at your locations yet.',
    loadFailed: 'The readiness list could not be loaded.',
    listLabel: 'Members ready for promotion',
    met: 'Met',
    promote: (step: string) => `Promote to ${step}`,
    confirmHeading: (name: string) => `Record a promotion for ${name}`,
    date: 'Date awarded',
    confirm: 'Record promotion',
    recording: 'Recording...',
    cancel: 'Cancel',
    recorded: (name: string) => `Promotion recorded for ${name}.`,
    alreadyRecorded:
      'This promotion was already recorded, possibly by someone else just now.',
    failed: 'The promotion could not be recorded.',
  },
  memberBelts: {
    heading: 'Belts',
    loadFailed: 'Belts could not be loaded.',
    empty: 'No rank recorded yet.',
    historyHeading: 'Promotion history',
    historyLabel: 'Promotions',
    recordedBy: (name: string) => `recorded by ${name}`,
    imported: 'imported',
  },
  progress: {
    documentTitle: 'My progress | {orgName}',
    heading: 'My progress',
    intro: 'Your rank, your promotions and what is left for your next stripe.',
    loadFailed: 'Your progress could not be loaded.',
    empty: 'No rank recorded yet. Ask a coach.',
    since: (date: string) => `since ${date}`,
    next: (step: string) => `Next: ${step}`,
    top: 'You hold the top rank in this system.',
    noRequirements: 'Your gym has not set requirements for your next step.',
    ready: 'You meet every requirement. A coach decides when to promote you.',
    leftHeading: 'Still to do',
    metHeading: 'Done',
    historyHeading: 'History',
  },
  // Shared by the belt pages.
  rank: {
    step: (rankName: string, stripes: number) =>
      stripes === 0
        ? rankName
        : `${rankName}, ${stripes} ${stripes === 1 ? 'stripe' : 'stripes'}`,
    check: {
      minClasses: (actual: number, required: number) =>
        `${actual} of ${required} classes`,
      minWeeksAtRank: (actual: number, required: number) =>
        `${actual} of ${required} weeks`,
      minAge: (actual: number, required: number) =>
        `Age ${actual} of ${required}`,
      curriculum: (name: string) => name,
    },
  },
} as const
