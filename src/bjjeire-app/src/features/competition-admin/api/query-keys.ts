/** Every competition, drafts included, as the organiser's list shows them. */
export const ADMIN_COMPETITIONS_KEY = ['admin-competitions'] as const
/** The organiser's sign-up list of one competition, all pages. */
export const adminRegistrationsKey = (id: string) =>
  ['admin-competition-registrations', id] as const
/** The organiser's results tab of one competition. */
export const adminResultsKey = (id: string) =>
  ['admin-competition-results', id] as const
/** The admin overview's competition counts (#8003). */
export const COMPETITION_ADMIN_SUMMARY_KEY = [
  'admin-competition-summary',
] as const
/** Sign-ups awaiting payment across every competition (#8003). */
export const SIGN_UPS_AWAITING_PAYMENT_KEY = [
  'admin-sign-ups-awaiting-payment',
] as const
