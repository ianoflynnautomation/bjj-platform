// Insights (spec 010): the today screen first (slice S5). specs/features/insights.md.
export const insights = {
  dashboard: {
    documentTitle: 'Dashboard | {orgName}',
    heading: 'Today',
    intro:
      'Where the gym stands today, at the locations you work at. Select a figure to see the records behind it.',
    signInMessage: 'Sign in with your staff passkey to see the dashboard.',
    loadFailed: 'The dashboard could not be loaded.',
    nothingOn:
      'No figures yet. Switch on Members, Timetable or Attendance on the features page to see them here.',
    figuresLabel: 'Figures for today',
    figures: {
      sessions: 'Classes today',
      checkIns: 'Check-ins today',
      activeMembers: 'Active members',
      newMembers: 'New members this week',
      newTrials: 'Trials this week',
      revenue: 'Revenue this month',
      failedPayments: 'Failed payments this month',
    },
    revenueLastMonth: 'Last month: {amount}',
    showRecords: 'Show the records behind {figure}',
    sessions: {
      heading: "Today's classes",
      empty: 'No classes today.',
      class: 'Class',
      time: 'Time',
      range: '{start} to {end}',
      checkIns: 'Checked in',
      booked: 'Booked',
      capacity: 'Places',
      noLimit: 'No limit',
      unnamed: 'Class',
    },
    trend: {
      heading: 'Check-ins, last 7 days',
      tableCaption: 'Check-ins on each of the last 7 days',
      day: 'Day',
      checkIns: 'Check-ins',
      bar: '{day}: {count} check-ins',
    },
    drilldown: {
      heading: '{figure}',
      count: '{count} records',
      total: 'Total: {amount}',
      close: 'Close list',
      loadFailed: 'These records could not be loaded.',
      empty: 'No records behind this figure.',
      unnamed: 'Unnamed',
    },
  },
} as const
