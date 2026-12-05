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
