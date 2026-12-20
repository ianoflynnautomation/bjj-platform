export const AccountNavTestIds = {
  ACCOUNT_LINK: 'competitor-account-link',
}

export const AccountSignInTestIds = {
  ROOT: 'competitor-sign-in',
  EMAIL: 'competitor-sign-in-email',
  BUTTON: 'competitor-sign-in-button',
}

export const AccountProfileTestIds = {
  ROOT: 'competitor-profile-page',
  EMAIL: 'competitor-profile-email',
  INCOMPLETE: 'competitor-profile-incomplete',
  FORM: 'competitor-profile-form',
  FORM_ERROR: 'competitor-profile-form-error',
  FORM_NOTICE: 'competitor-profile-form-notice',
  SUBMIT: 'competitor-profile-submit',
  ACADEMY_SUGGESTIONS: 'competitor-profile-academy-suggestions',
  ACADEMY_OPTION: 'competitor-profile-academy-option',
  COMPETITOR_DETAILS_LATER: 'account-competitor-details-later',
  HISTORY: 'competitor-history',
  HISTORY_GOLD: 'competitor-history-gold',
  HISTORY_SILVER: 'competitor-history-silver',
  HISTORY_BRONZE: 'competitor-history-bronze',
  HISTORY_EMPTY: 'competitor-history-empty',
  HISTORY_ROW: 'competitor-history-row',
  SIGN_OUT: 'competitor-sign-out',
  DELETE: 'competitor-delete-account',
  DELETE_CONFIRM: 'competitor-delete-account-confirm',
  DELETE_CANCEL: 'competitor-delete-account-cancel',
  DELETE_ERROR: 'competitor-delete-account-error',
  EXPORT: 'account-export-data',
  EXPORT_ERROR: 'account-export-data-error',
}

/** The account's sections (#7002). New ids use account names; older ones keep theirs until bjjeire-tests moves (T064). */
export const AccountTabsTestIds = {
  ROOT: 'account-tabs',
  DETAILS: 'account-tab-details',
  SIGN_UPS: 'account-tab-sign-ups',
  ORDERS: 'account-tab-orders',
  BOOKINGS: 'account-tab-bookings',
  PHONE: 'account-tab-phone',
}

export const AccountOrdersTestIds = {
  ROOT: 'account-orders-page',
  EMPTY: 'account-orders-empty',
  ROW: 'account-orders-row',
  ROW_LINK: 'account-orders-row-link',
  ROW_STATUS: 'account-orders-row-status',
  ROW_RESUME: 'account-orders-row-resume',
  UNVERIFIED_EMAIL: 'account-orders-unverified-email',
}

/** The competitor-details step of a first competition sign-up (#7004). */
export const CompetitorDetailsStepTestIds = {
  ROOT: 'competitor-details-step',
}

/** The organiser's account tools at /admin/accounts (#7030 to #7032). */
export const AccountAdminTestIds = {
  ROOT: 'account-admin-page',
  SEARCH: 'account-admin-search',
  SEARCH_SUBMIT: 'account-admin-search-submit',
  NOT_FOUND: 'account-admin-not-found',
  ERROR: 'account-admin-error',
  ACCOUNT: 'account-admin-account',
  SIGN_UP_ROW: 'account-admin-sign-up-row',
  ORDER_ROW: 'account-admin-order-row',
  DELETE: 'account-admin-delete',
  DELETE_CONFIRM: 'account-admin-delete-confirm',
  DELETE_CANCEL: 'account-admin-delete-cancel',
  DELETE_ERROR: 'account-admin-delete-error',
  DELETED: 'account-admin-deleted',
}
