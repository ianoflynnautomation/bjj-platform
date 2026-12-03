import { paths } from '@/config/paths'
import type { FeatureFlagRequirement } from '@/features/feature-flags/client'
import {
  lazyWithPreload,
  type PreloadableComponent,
} from '@/lib/lazy-with-preload'

export interface FeatureConfig {
  flag: FeatureFlagRequirement
  path: string
  Component: PreloadableComponent
}

export const features = [
  {
    flag: 'BjjEvents',
    path: paths.events.path,
    Component: lazyWithPreload(() => import('@/pages/EventsPage')),
  },
  {
    flag: 'Gyms',
    path: paths.gyms.path,
    Component: lazyWithPreload(() => import('@/pages/GymsPage')),
  },
  {
    flag: 'Competitions',
    path: paths.competitions.path,
    Component: lazyWithPreload(() => import('@/pages/CompetitionsPage')),
  },
  {
    // The directory keeps its Stores flag; only the visible name and address became Shop.
    // Shop stays while either the directory or merch is on (#6028), unlike Competitions (#3015).
    flag: ['Stores', 'Merch'],
    path: paths.shop.path,
    Component: lazyWithPreload(() => import('@/pages/ShopPage')),
  },
] as const satisfies readonly FeatureConfig[]

/**
 * Pages reached from a feature's landing page. They are never a navigation
 * entry or the default landing path. BJJ Éire competition pages sit under
 * /competitions but follow BjjEireCompetitions, not Competitions (#3015).
 * Merch pages sit under /shop and /admin/shop and follow Merch (#6026).
 */
export const featureSubRoutes = [
  {
    flag: 'Merch',
    path: paths.product.path,
    Component: lazyWithPreload(() => import('@/pages/ProductPage')),
  },
  {
    flag: 'Merch',
    path: paths.basket.path,
    Component: lazyWithPreload(() => import('@/pages/BasketPage')),
  },
  {
    flag: 'Merch',
    path: paths.checkout.path,
    Component: lazyWithPreload(() => import('@/pages/CheckoutPage')),
  },
  {
    flag: 'Merch',
    path: paths.checkoutComplete.path,
    Component: lazyWithPreload(() => import('@/pages/CheckoutCompletePage')),
  },
  {
    // The organiser's one admin area: it exists while either part it manages is on (#8001).
    flag: ['BjjEireCompetitions', 'Merch'],
    path: paths.admin.path,
    Component: lazyWithPreload(() => import('@/pages/AdminPage')),
  },
  {
    // The organiser's account tools serve the one account, so they stay while either part is on (#7030, ADR-0019).
    flag: ['BjjEireCompetitions', 'Merch'],
    path: paths.adminAccounts.path,
    Component: lazyWithPreload(() => import('@/pages/AdminAccountsPage')),
  },
  {
    flag: 'Merch',
    path: paths.adminShop.path,
    Component: lazyWithPreload(() => import('@/pages/AdminShopPage')),
  },
  {
    // The sales and stock dashboard is the admin area's own tab, not a part of Shop (#8005).
    flag: 'Merch',
    path: paths.adminDashboard.path,
    Component: lazyWithPreload(() => import('@/pages/AdminDashboardPage')),
  },
  {
    flag: 'Merch',
    path: paths.adminShopProduct.path,
    Component: lazyWithPreload(() => import('@/pages/AdminShopProductPage')),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.bjjEireCompetition.path,
    Component: lazyWithPreload(() => import('@/pages/BjjEireCompetitionPage')),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.bjjEireCompetitionSignUp.path,
    Component: lazyWithPreload(() => import('@/pages/SignUpPage')),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.bjjEireCompetitionSignUpComplete.path,
    Component: lazyWithPreload(() => import('@/pages/SignUpCompletePage')),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.adminBjjEireCompetitions.path,
    Component: lazyWithPreload(
      () => import('@/pages/AdminBjjEireCompetitionsPage')
    ),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.adminSignUpsAwaitingPayment.path,
    Component: lazyWithPreload(
      () => import('@/pages/AdminSignUpsAwaitingPaymentPage')
    ),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.adminBjjEireCompetition.path,
    Component: lazyWithPreload(
      () => import('@/pages/AdminBjjEireCompetitionPage')
    ),
  },
  {
    // One account for competitions and merch: it stays while either is on (#7001, ADR-0019).
    flag: ['BjjEireCompetitions', 'Merch'],
    path: paths.accountProfile.path,
    Component: lazyWithPreload(() => import('@/pages/ProfilePage')),
  },
  {
    flag: 'Merch',
    path: paths.accountOrders.path,
    Component: lazyWithPreload(() => import('@/pages/AccountOrdersPage')),
  },
  {
    flag: 'Merch',
    path: paths.accountOrder.path,
    Component: lazyWithPreload(() => import('@/pages/AccountOrderPage')),
  },
  {
    flag: 'BjjEireCompetitions',
    path: paths.accountSignUps.path,
    Component: lazyWithPreload(() => import('@/pages/MySignUpsPage')),
  },
] as const satisfies readonly FeatureConfig[]

export const AboutPage = lazyWithPreload(() => import('@/pages/AboutPage'))
