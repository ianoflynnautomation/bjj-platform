/** Every competition, drafts included, as the organiser's list shows them. */
export const ADMIN_BJJEIRE_COMPETITIONS_KEY = [
  'admin-bjjeire-competitions',
] as const
/** The organiser's sign-up list of one competition, all pages. */
export const adminRegistrationsKey = (id: string) =>
  ['admin-bjjeire-competition-registrations', id] as const
/** The organiser's results tab of one competition. */
export const adminResultsKey = (id: string) =>
  ['admin-bjjeire-competition-results', id] as const
/** The admin overview's competition counts (#8003). */
export const BJJEIRE_COMPETITION_ADMIN_SUMMARY_KEY = [
  'admin-bjjeire-competition-summary',
] as const
/** Sign-ups awaiting payment across every competition (#8003). */
export const SIGN_UPS_AWAITING_PAYMENT_KEY = [
  'admin-sign-ups-awaiting-payment',
] as const
