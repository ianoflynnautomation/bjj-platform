export const API_VERSION = 'v1'
export const API_BASE_PATH = `/api/${API_VERSION}`

export const API_RESOURCE_ROUTES = {
  featureFlags: '/featureflag',
  competitions: '/competition',
  competitionsAdmin: '/competition/admin',
  academySuggestions: '/competition/academies',
  account: '/account',
  accountAdmin: '/account/admin',
  registration: '/registration',
  localSignIn: '/local-sign-in',
  products: '/product',
  productsAdmin: '/product/admin',
  orders: '/order',
  ordersAdmin: '/order/admin',
  organisationAdmin: '/organisation/admin',
  staffSession: '/staff/session',
  staffMe: '/staff/me',
  staffAdmin: '/staff/admin',
  staffAdminLogins: '/staff/admin/login',
  staffAdminSupportGrants: '/staff/admin/support-grant',
} as const

export const API_ROUTES = {
  featureFlags: `${API_BASE_PATH}${API_RESOURCE_ROUTES.featureFlags}`,
  competitions: `${API_BASE_PATH}${API_RESOURCE_ROUTES.competitions}`,
  competitionsAdmin: `${API_BASE_PATH}${API_RESOURCE_ROUTES.competitionsAdmin}`,
  academySuggestions: `${API_BASE_PATH}${API_RESOURCE_ROUTES.academySuggestions}`,
  account: `${API_BASE_PATH}${API_RESOURCE_ROUTES.account}`,
  accountAdmin: `${API_BASE_PATH}${API_RESOURCE_ROUTES.accountAdmin}`,
  registration: `${API_BASE_PATH}${API_RESOURCE_ROUTES.registration}`,
  localSignIn: `${API_BASE_PATH}${API_RESOURCE_ROUTES.localSignIn}`,
  products: `${API_BASE_PATH}${API_RESOURCE_ROUTES.products}`,
  productsAdmin: `${API_BASE_PATH}${API_RESOURCE_ROUTES.productsAdmin}`,
  orders: `${API_BASE_PATH}${API_RESOURCE_ROUTES.orders}`,
  ordersAdmin: `${API_BASE_PATH}${API_RESOURCE_ROUTES.ordersAdmin}`,
  organisationAdmin: `${API_BASE_PATH}${API_RESOURCE_ROUTES.organisationAdmin}`,
  staffSession: `${API_BASE_PATH}${API_RESOURCE_ROUTES.staffSession}`,
  staffMe: `${API_BASE_PATH}${API_RESOURCE_ROUTES.staffMe}`,
  staffAdminLogins: `${API_BASE_PATH}${API_RESOURCE_ROUTES.staffAdminLogins}`,
  staffAdminSupportGrants: `${API_BASE_PATH}${API_RESOURCE_ROUTES.staffAdminSupportGrants}`,
  donateBitcoinQr: `${API_BASE_PATH}/donate/bitcoin/qr`,
} as const
