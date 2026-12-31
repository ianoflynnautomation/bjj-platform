import type { StaffMeDto, StaffRole } from '@/types/staff'

/**
 * The parts of the admin area, and the roles that may use each (spec 007
 * FR-001a). The API's `StaffPermission` is the rule; this only keeps the
 * screens from offering what the API refuses (#9103).
 */
const AREAS = {
  overview: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  competitions: ['OWNER', 'MANAGER', 'COACH'],
  // Create, edit, publish, finish and cancel; move, cancel and refund sign-ups. A coach views and records results.
  competitionsManage: ['OWNER', 'MANAGER'],
  signUpsAwaitingPayment: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  shop: ['OWNER', 'MANAGER', 'FRONT_DESK'],
  shopManage: ['OWNER', 'MANAGER'],
  moneyFigures: ['OWNER', 'MANAGER'],
  refunds: ['OWNER', 'MANAGER'],
  locations: ['OWNER', 'MANAGER'],
  // A manager only views their locations.
  locationsManage: ['OWNER'],
  // Where the organisation is paid (spec 007 slice 6, #9120).
  payments: ['OWNER'],
  accounts: ['OWNER'],
  staff: ['OWNER'],
  // Which Gym and Insights features are on (spec 010, #9205). Owners only.
  features: ['OWNER'],
  // Members, while Gym is on. Every staff role can see them (spec 010 slice S2).
  members: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  // Plans and the timetable are the owner's and a manager's.
  plans: ['OWNER', 'MANAGER'],
  timetable: ['OWNER', 'MANAGER'],
  // A hand payment, where Billing is off. A coach does not record one.
  paymentRecord: ['OWNER', 'MANAGER', 'FRONT_DESK'],
  // Check-in and the roll. Front desk records attendance (spec 010, #9220).
  attendance: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  // Who may come in. Owners and managers read the log (spec 010, #9262).
  accessLog: ['OWNER', 'MANAGER'],
  // Pairing a tablet. The device token cannot do this (spec 010, #9220).
  kioskPair: ['OWNER', 'MANAGER'],
  // Belt systems, requirements and the curriculum are the owner's (spec 010, #9230).
  belts: ['OWNER'],
  // The readiness list and promotions: owners, managers and coaches (#9231, #9232).
  beltReadiness: ['OWNER', 'MANAGER', 'COACH'],
  // The today screen: every role, each for their own locations. Money figures stay owners' and managers' (#9282).
  dashboard: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  // Discounts: owners and managers (#9213). Each location's billing rules are the owner's (T108).
  billing: ['OWNER', 'MANAGER'],
  billingSettings: ['OWNER'],
  // Bookings (spec 010 slice S7): the page shows each role its part.
  bookings: ['OWNER', 'MANAGER', 'COACH', 'FRONT_DESK'],
  // Class lists and cancelling for a member: BOOKING_MANAGE.
  bookingClassList: ['OWNER', 'MANAGER', 'FRONT_DESK'],
  // Each location's cancellation rules.
  bookingRules: ['OWNER', 'MANAGER'],
  // Private-lesson times; a coach manages only their own.
  privateSlots: ['OWNER', 'MANAGER', 'COACH'],
  // The till (spec 010 slice S9): selling is POS_SELL; closing the day TILL_CLOSE; items and readers owners' and managers'.
  till: ['OWNER', 'MANAGER', 'FRONT_DESK'],
  tillClose: ['OWNER', 'MANAGER'],
  tillSetup: ['OWNER', 'MANAGER'],
  // Reports and attendance analytics (spec 010 slice S10): REPORT_VIEW. Revenue also needs moneyFigures.
  reports: ['OWNER', 'MANAGER'],
  // The revenue forecast (spec 010 slice S11): MONEY_FIGURES. The financial year end is the owner's.
  forecast: ['OWNER', 'MANAGER'],
  financialYearEnd: ['OWNER'],
  // Member insights (spec 010 slice S12): INSIGHTS_VIEW. Never the front desk.
  memberInsights: ['OWNER', 'MANAGER', 'COACH'],
} as const satisfies Record<string, readonly StaffRole[]>

export type StaffArea = keyof typeof AREAS

/** Whether this staff member's role covers this part of the admin area. */
export function mayUse(staff: StaffMeDto | null, area: StaffArea): boolean {
  if (staff === null) {
    return false
  }
  // Support access acts as an owner, except that the API refuses it the feature switches (#9106, #9205).
  if (staff.support && area === 'features') {
    return false
  }
  return (AREAS[area] as readonly StaffRole[]).includes(staff.role)
}
