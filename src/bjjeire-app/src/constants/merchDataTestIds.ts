// Test ids for BJJ Éire merch (specs/003-bjjeire-merch-shop). bjjeire-tests
// selects by these values, so renaming one is a breaking change there.
/** Shop's heading. The values are the old Stores page's, which bjjeire-tests already selects. */
export const ShopPageTestIds = {
  HEADER: 'stores-page-header',
  HEADER_TITLE: 'stores-page-header-title',
  HEADER_TOTAL: 'stores-page-header-total',
} as const

export const MerchFeaturedTestIds = {
  SECTION: 'merch-featured',
  LIST: 'merch-featured-list',
  CARD: 'merch-featured-card',
} as const

export const MerchCardTestIds = {
  IMAGE: 'merch-card-image',
  PLACEHOLDER: 'merch-card-placeholder',
  NAME: 'merch-card-name',
  KIND: 'merch-card-kind',
  PRICE: 'merch-card-price',
  OUT_OF_STOCK: 'merch-card-out-of-stock',
  LINK: 'merch-card-link',
} as const

export const ProductPageTestIds = {
  ROOT: 'product-page',
  NAME: 'product-page-name',
  KIND: 'product-page-kind',
  PRICE: 'product-page-price',
  DESCRIPTION: 'product-page-description',
  PHOTOS: 'product-page-photos',
  PHOTO: 'product-page-photo',
  SIZES: 'product-page-sizes',
  SIZE: 'product-page-size',
  NOT_FOUND: 'product-page-not-found',
} as const

export const MerchAdminTestIds = {
  LIST: 'merch-admin-list',
  LIST_ITEM: 'merch-admin-list-item',
  LIST_ITEM_STATUS: 'merch-admin-list-item-status',
  FORM: 'merch-admin-product-form',
  FORM_ERROR: 'merch-admin-product-form-error',
  PHOTOS: 'merch-admin-photos',
  PHOTO: 'merch-admin-photo',
  PHOTO_INPUT: 'merch-admin-photo-input',
  PHOTO_ERROR: 'merch-admin-photo-error',
  STOCK: 'merch-admin-stock',
  STOCK_ERROR: 'merch-admin-stock-error',
  STATUS: 'merch-admin-product-status',
  ACTION_ERROR: 'merch-admin-action-error',
} as const

export const MerchAdminOrderTestIds = {
  TABS: 'merch-admin-tabs',
  LIST: 'merch-admin-orders',
  FILTER: 'merch-admin-orders-filter',
  REFUND_FILTER: 'merch-admin-orders-refund-filter',
  EXPORT: 'merch-admin-orders-export',
  EMPTY: 'merch-admin-orders-empty',
  ROW: 'merch-admin-order-row',
  ROW_NUMBER: 'merch-admin-order-number',
  ROW_STATUS: 'merch-admin-order-status',
  ROW_REFUND: 'merch-admin-order-refund',
  ROW_SHOPPER: 'merch-admin-order-shopper',
  NOTICE: 'merch-admin-orders-notice',
  ERROR: 'merch-admin-orders-error',
  SETTINGS: 'merch-admin-settings',
  SETTINGS_ERROR: 'merch-admin-settings-error',
} as const

/** The organiser's sales and stock dashboard (User Story 6). */
export const MerchAdminDashboardTestIds = {
  ROOT: 'merch-admin-dashboard',
  PERIOD: 'merch-admin-dashboard-period',
  RANGE: 'merch-admin-dashboard-range',
  TOTAL: 'merch-admin-dashboard-total',
  TOTAL_VALUE: 'merch-admin-dashboard-total-value',
  BEST_SELLERS: 'merch-admin-dashboard-best-sellers',
  BEST_SELLER_ROW: 'merch-admin-dashboard-best-seller',
  UNITS: 'merch-admin-dashboard-units',
  NO_SALES: 'merch-admin-dashboard-no-sales',
  STOCK: 'merch-admin-dashboard-stock',
  STOCK_ROW: 'merch-admin-dashboard-stock-row',
  STOCK_STATUS: 'merch-admin-dashboard-stock-status',
} as const

export const BasketTestIds = {
  BADGE: 'basket-badge',
  BADGE_COUNT: 'basket-badge-count',
  MENU_LINK: 'basket-menu-link',
  ADD: 'product-add-to-basket',
  ADD_MESSAGE: 'product-add-to-basket-message',
  ROOT: 'basket-page',
  EMPTY: 'basket-empty',
  LINE: 'basket-line',
  LINE_NAME: 'basket-line-name',
  LINE_SIZE: 'basket-line-size',
  LINE_PRICE: 'basket-line-price',
  LINE_TOTAL: 'basket-line-total',
  LINE_QUANTITY: 'basket-line-quantity',
  LINE_REMOVE: 'basket-line-remove',
  RESUME: 'basket-resume',
  RESUME_BUTTON: 'basket-resume-button',
  LINE_PROBLEM: 'basket-line-problem',
  ITEMS_TOTAL: 'basket-items-total',
  CHECKOUT: 'basket-checkout',
} as const

export const CheckoutTestIds = {
  ROOT: 'checkout-page',
  EMPTY: 'checkout-empty',
  ITEMS: 'checkout-items-total',
  DELIVERY: 'checkout-delivery',
  TOTAL: 'checkout-total',
  FORM: 'checkout-form',
  SUBMIT: 'checkout-submit',
  SIGNED_IN: 'checkout-signed-in',
  ERROR: 'checkout-error',
  CHANGES: 'checkout-changes',
  CHANGE: 'checkout-change',
} as const

export const OrderPageTestIds = {
  ROOT: 'order-page',
  NUMBER: 'order-number',
  STATUS: 'order-status',
  MESSAGE: 'order-message',
  LINE: 'order-line',
  ITEMS: 'order-items-total',
  DELIVERY: 'order-delivery',
  TOTAL: 'order-total',
  ADDRESS: 'order-address',
  RESUME: 'order-resume',
  ERROR: 'order-error',
  NOT_FOUND: 'order-not-found',
  OTHER_EMAIL: 'order-not-found-other-email',
} as const

/** The page Stripe returns to (#7011). */
export const CheckoutCompleteTestIds = {
  ROOT: 'checkout-complete-page',
  NUMBER: 'checkout-complete-number',
  STATE: 'checkout-complete-state',
  VIEW_ORDER: 'checkout-complete-view-order',
  NOT_FOUND: 'checkout-complete-not-found',
} as const
