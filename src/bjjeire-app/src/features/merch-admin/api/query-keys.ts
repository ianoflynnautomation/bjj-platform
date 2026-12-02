/** Every product, drafts included, as the organiser's list shows them. */
export const ADMIN_PRODUCTS_KEY = ['admin-products'] as const
/** The organiser's orders list; the status filter and page follow. */
export const ADMIN_ORDERS_KEY = ['admin-orders'] as const
/** The shop's settings: the delivery fee. */
export const SHOP_SETTINGS_KEY = ['shop-settings'] as const
/** One product in the organiser's editor. */
export const adminProductKey = (id: string) => ['admin-product', id] as const
/** The admin overview's shop counts (#8003). */
export const ORDER_ADMIN_SUMMARY_KEY = ['admin-order-summary'] as const
/** The organiser's sales and stock dashboard; the period and dates follow (#6022). */
export const ADMIN_DASHBOARD_KEY = ['admin-shop-dashboard'] as const
