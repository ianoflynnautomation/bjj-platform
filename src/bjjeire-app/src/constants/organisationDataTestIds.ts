/** Locations an owner manages (spec 007, #9110). */
export const OrganisationTestIds = {
  ROOT: 'admin-locations',
  LIST: 'admin-locations-list',
  ROW: 'admin-location-row',
  EMPTY: 'admin-locations-empty',
  ERROR: 'admin-locations-error',
  FORM: 'admin-location-form',
  SUBMIT: 'admin-location-submit',
  CLOSE: 'admin-location-close',
  EDIT: 'admin-location-edit',
  NOTICE: 'admin-location-notice',
} as const

/** The hosting location on a competition or product form (#9113). */
export const HostingLocationTestIds = {
  COMPETITION: 'competition-hosting-location',
  PRODUCT: 'product-hosting-location',
} as const

/** The owner's payment accounts (spec 007 slice 6, #9120). */
export const PaymentsTestIds = {
  ROOT: 'admin-payments',
  ERROR: 'admin-payments-error',
  FEE: 'admin-payments-fee',
  MODE: 'admin-payments-mode',
  PAYEE: 'admin-payments-payee',
  PAYEE_STATE: 'admin-payments-payee-state',
  CONNECT: 'admin-payments-connect',
  BLOCKED: 'admin-payments-blocked',
  SWITCH_FORM: 'admin-payments-switch',
  NOTICE: 'admin-payments-notice',
} as const
