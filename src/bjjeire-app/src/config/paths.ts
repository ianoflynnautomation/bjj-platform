export const paths = {
  home: {
    path: '/',
    label: 'Home',
    getHref: () => '/',
  },
  competitions: {
    path: '/competitions',
    label: 'Competitions',
    getHref: () => '/competitions',
  },
  shop: {
    path: '/shop',
    label: 'Shop',
    getHref: () => '/shop',
  },
  product: {
    path: '/shop/products/:slug',
    label: 'Product',
    getHref: (slug: string) => `/shop/products/${encodeURIComponent(slug)}`,
  },
  basket: {
    path: '/shop/basket',
    label: 'Basket',
    getHref: () => '/shop/basket',
  },
  checkout: {
    path: '/shop/checkout',
    label: 'Checkout',
    getHref: () => '/shop/checkout',
  },
  checkoutComplete: {
    path: '/shop/checkout/complete',
    label: 'Thank you',
    getHref: (session: string) =>
      `/shop/checkout/complete?session_id=${encodeURIComponent(session)}`,
  },
  admin: {
    path: '/admin',
    label: 'Admin',
    getHref: () => '/admin',
  },
  /** Where the gym stands today: every staff role, while Dashboard is on (spec 010 slice S5, #9280). */
  adminDashboard: {
    path: '/admin/dashboard',
    label: 'Dashboard',
    getHref: () => '/admin/dashboard',
  },
  /**
   * The organiser's sales and stock dashboard, its own admin tab while merch is on (#8005, #6022). It was at
   * /admin/dashboard until spec 010 slice S5; that path still leads here while Dashboard is off.
   */
  adminShopDashboard: {
    path: '/admin/shop/dashboard',
    label: 'Sales dashboard',
    getHref: () => '/admin/shop/dashboard',
  },
  /** The organiser's account tools, its own admin tab while either competitions or merch is on (#7030, #8005). */
  adminAccounts: {
    path: '/admin/accounts',
    label: 'Accounts',
    getHref: () => '/admin/accounts',
  },
  /** The organiser's locations, while either competitions or merch is on (#9110). */
  adminLocations: {
    path: '/admin/locations',
    label: 'Locations',
    getHref: () => '/admin/locations',
  },
  /** The owner's payment accounts and the platform fee (spec 007 slice 6, #9120). */
  adminPayments: {
    path: '/admin/payments',
    label: 'Payments',
    getHref: () => '/admin/payments',
  },
  /** The owner's Gym and Insights switches (spec 010, #9200). Open with competitions and merch off. */
  adminFeatures: {
    path: '/admin/features',
    label: 'Features',
    getHref: () => '/admin/features',
  },
  /** Members, while Gym is on (spec 010 slice S2). */
  adminMembers: {
    path: '/admin/members',
    label: 'Members',
    getHref: () => '/admin/members',
  },
  /** One member, including a hand-recorded payment where Billing is off. */
  adminMember: {
    path: '/admin/members/:id',
    label: 'Member',
    getHref: (id: string) => `/admin/members/${encodeURIComponent(id)}`,
  },
  /** Membership plans. The owner's and a manager's. */
  adminPlans: {
    path: '/admin/plans',
    label: 'Plans',
    getHref: () => '/admin/plans',
  },
  /** Classes and sessions. The owner's and a manager's. */
  adminTimetable: {
    path: '/admin/timetable',
    label: 'Timetable',
    getHref: () => '/admin/timetable',
  },
  /** Who checked in. Every staff role, while Attendance is on (spec 010 slice S3). */
  adminAttendance: {
    path: '/admin/attendance',
    label: 'Attendance',
    getHref: () => '/admin/attendance',
  },
  /** Every attempt to come in. Owners and managers, while Facility Access is on. */
  adminAccessLog: {
    path: '/admin/access-log',
    label: 'Access log',
    getHref: () => '/admin/access-log',
  },
  /** Belt systems, requirements and the curriculum. The owner's, while Belt tracking is on (spec 010 slice S4). */
  adminBelts: {
    path: '/admin/belts',
    label: 'Belts',
    getHref: () => '/admin/belts',
  },
  /** Members ready for their next stripe or belt. Owners, managers and coaches record promotions here. */
  adminBeltsReadiness: {
    path: '/admin/belts/readiness',
    label: 'Readiness',
    getHref: () => '/admin/belts/readiness',
  },
  /** The signed-in member's rank, history and what is left (#9233). */
  /** Joining online while Billing is on (spec 010 slice S6, #9211). Public. */
  join: {
    path: '/join',
    label: 'Join',
    getHref: () => '/join',
  },
  /** Where the payment provider sends a new member back. */
  joinComplete: {
    path: '/join/complete',
    label: 'Welcome',
    getHref: () => '/join/complete',
  },
  /** The members' phone home: today, the next booking and the check-in code (#9270). */
  memberHome: {
    path: '/m',
    label: 'Today',
    getHref: () => '/m',
  },
  /** Classes at the locations where the member trains (#9270). */
  memberTimetable: {
    path: '/m/timetable',
    label: 'Timetable',
    getHref: () => '/m/timetable',
  },
  /** The signed-in member's plan (#9270). */
  memberMembership: {
    path: '/m/membership',
    label: 'Membership',
    getHref: () => '/m/membership',
  },
  /** The signed-in payer's invoices and payment method (#9215). */
  memberBilling: {
    path: '/m/billing',
    label: 'My billing',
    getHref: () => '/m/billing',
  },
  /** Discounts, and each location's billing rules. Owners and managers. */
  adminBilling: {
    path: '/admin/billing',
    label: 'Billing',
    getHref: () => '/admin/billing',
  },
  /** The signed-in member's class bookings, waitlist places and private lessons (#9240, #9243). */
  memberBookings: {
    path: '/m/bookings',
    label: 'My bookings',
    getHref: () => '/m/bookings',
  },
  /** A visitor books a trial class while Booking is on (#9244). Public. */
  trial: {
    path: '/trial',
    label: 'Try a class',
    getHref: () => '/trial',
  },
  /** Class lists, cancellation rules and private-lesson times. */
  adminBookings: {
    path: '/admin/bookings',
    label: 'Bookings',
    getHref: () => '/admin/bookings',
  },
  /** The front desk's till: sales, the card reader and closing the day (spec 010 slice S9). */
  adminTill: {
    path: '/admin/till',
    label: 'Till',
    getHref: () => '/admin/till',
  },
  /** Revenue, retention and attendance reports, export and scheduled emails (spec 010 slice S10). */
  adminReports: {
    path: '/admin/reports',
    label: 'Reports',
    getHref: () => '/admin/reports',
  },
  /** Peak hours and which classes fill (spec 010 slice S10). */
  adminAttendanceAnalytics: {
    path: '/admin/attendance-analytics',
    label: 'Attendance patterns',
    getHref: () => '/admin/attendance-analytics',
  },
  /** Revenue to the financial year end, with what-ifs (spec 010 slice S11). */
  adminForecast: {
    path: '/admin/forecast',
    label: 'Revenue forecast',
    getHref: () => '/admin/forecast',
  },
  /** Who is thriving and who is drifting (spec 010 slice S12). Owners, managers and coaches. */
  adminMemberInsights: {
    path: '/admin/member-insights',
    label: 'Member insights',
    getHref: () => '/admin/member-insights',
  },
  /** The signed-in member's own settings: the member insights opt-out (#9324). */
  memberSettings: {
    path: '/m/settings',
    label: 'My settings',
    getHref: () => '/m/settings',
  },
  memberProgress: {
    path: '/m/progress',
    label: 'My progress',
    getHref: () => '/m/progress',
  },
  /** The paired check-in tablet. Full screen, with no site navigation. */
  kiosk: {
    path: '/kiosk',
    label: 'Check-in',
    getHref: () => '/kiosk',
  },
  /** The owner's staff logins and support access (spec 007, #9101, #9106). */
  adminStaff: {
    path: '/admin/staff',
    label: 'Staff',
    getHref: () => '/admin/staff',
  },
  /** Staff sign-in with a passkey, or a request for an emailed link (spec 007, #9101). */
  staffSignIn: {
    path: '/staff/sign-in',
    label: 'Staff sign-in',
    getHref: () => '/staff/sign-in',
  },
  /** Where an emailed staff link lands: an invitation, a sign-in link or a support link (#9101, #9106). */
  staffSignInLink: {
    path: '/staff/sign-in/link',
    label: 'Signing in',
    getHref: (token: string) =>
      `/staff/sign-in/link?token=${encodeURIComponent(token)}`,
  },
  adminShop: {
    path: '/admin/shop',
    label: 'Manage shop',
    getHref: () => '/admin/shop',
  },
  /** The shop's orders tab filtered to paid orders not yet dispatched (#8003). */
  adminShopOrdersAwaitingDispatch: {
    path: '/admin/shop',
    label: 'Orders awaiting dispatch',
    getHref: () => '/admin/shop?tab=orders&status=CONFIRMED',
  },
  /** The shop's orders tab filtered to refunds pending or failed (#8003). */
  adminShopUnsettledRefunds: {
    path: '/admin/shop',
    label: 'Unsettled refunds',
    getHref: () => '/admin/shop?tab=orders&refund=unsettled',
  },
  adminShopProduct: {
    path: '/admin/shop/products/:id',
    label: 'Manage product',
    getHref: (id: string) => `/admin/shop/products/${encodeURIComponent(id)}`,
  },
  competition: {
    path: '/competitions/:slug',
    label: 'Competition',
    getHref: (slug: string) => `/competitions/${encodeURIComponent(slug)}`,
  },
  competitionSignUp: {
    path: '/competitions/:slug/signup',
    label: 'Sign up',
    getHref: (slug: string, registrationId?: string) =>
      `/competitions/${encodeURIComponent(slug)}/signup${registrationId ? `?registration=${encodeURIComponent(registrationId)}` : ''}`,
  },
  competitionSignUpComplete: {
    path: '/competitions/:slug/signup/complete',
    label: 'Sign-up payment',
    getHref: (slug: string, registrationId: string) =>
      `/competitions/${encodeURIComponent(slug)}/signup/complete?registration=${encodeURIComponent(registrationId)}`,
  },
  adminCompetitions: {
    path: '/admin/competitions',
    label: 'Manage competitions',
    getHref: () => '/admin/competitions',
  },
  /** The competitions list filtered to those open for sign-up (#8003). */
  adminCompetitionsOpen: {
    path: '/admin/competitions',
    label: 'Competitions open for sign-up',
    getHref: () => '/admin/competitions?open=true',
  },
  adminSignUpsAwaitingPayment: {
    path: '/admin/competitions/awaiting-payment',
    label: 'Sign-ups awaiting payment',
    getHref: () => '/admin/competitions/awaiting-payment',
  },
  adminCompetition: {
    path: '/admin/competitions/:id',
    label: 'Manage competition',
    getHref: (id: string) => `/admin/competitions/${encodeURIComponent(id)}`,
  },
  accountProfile: {
    path: '/account/profile',
    label: 'My account',
    getHref: () => '/account/profile',
  },
  accountOrders: {
    path: '/account/orders',
    label: 'My orders',
    getHref: () => '/account/orders',
  },
  accountOrder: {
    path: '/account/orders/:id',
    label: 'Order',
    getHref: (id: string) => `/account/orders/${encodeURIComponent(id)}`,
  },
  accountSignUps: {
    path: '/account/signups',
    label: 'My sign-ups',
    getHref: () => '/account/signups',
  },
  /** Both features off, or the switch list failed to load (#9163). Not in the site map. */
  unavailable: {
    path: '/unavailable',
    label: 'Unavailable',
    getHref: () => '/unavailable',
  },
  /** Where old links to the retired Irish directory land (spec 006, #9002). Not in the site map; noindex. */
  directoryClosed: {
    path: '/directory-closed',
    label: 'Directory closed',
    getHref: () => '/directory-closed',
  },
} as const

/**
 * Old addresses that still lead somewhere. The Irish directory of gyms, events
 * and stores was retired (spec 006, #9002): a bookmark or search result for any
 * of them, or anything under them, lands on the closure page, whichever
 * features are on. No replacement for the item is looked for.
 */
export const legacyRedirects = [
  { from: '/gyms/*', to: paths.directoryClosed.path },
  { from: '/events/*', to: paths.directoryClosed.path },
  { from: '/stores/*', to: paths.directoryClosed.path },
] as const
