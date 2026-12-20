import { branding } from '@/config/branding'
import { shared } from './shared'
import { competitions } from './competitions'
import { shop } from './shop'
import { directoryClosed } from './directory-closed'
import { merch, merchAdmin } from './merch'
import { brand, navigation, footer } from './layout'
import { configurationError, unavailable } from './configuration'
import { competition, competitionAdmin } from './competition'
import { account } from './account'
import { registrations } from './registrations'
import { admin } from './admin'
import { accountAdmin } from './account-admin'
import { organisation } from './organisation'
import { staff } from './staff'
import { payments } from './payments'
import { featuresAdmin } from './features'
import { gym } from './gym'
import { kiosk } from './kiosk'
import { insights } from './insights'
import { billing } from './billing'
import { booking } from './booking'
import { pos } from './pos'
import { memberApp } from './memberApp'

const rawContent = {
  shared,
  competitions,
  shop,
  directoryClosed,
  merch,
  merchAdmin,
  brand,
  navigation,
  footer,
  configurationError,
  unavailable,
  competition,
  competitionAdmin,
  account,
  registrations,
  admin,
  accountAdmin,
  organisation,
  staff,
  payments,
  featuresAdmin,
  gym,
  kiosk,
  insights,
  billing,
  booking,
  pos,
  memberApp,
} as const

function fillOrganisationCopy<T>(value: T): T {
  if (typeof value === 'string') {
    if (!value.includes('{orgName}')) {
      return value
    }
    return value.replaceAll('{orgName}', branding().organisationName) as T
  }
  if (Array.isArray(value)) {
    const filled: unknown[] = []
    for (const item of value) {
      filled.push(fillOrganisationCopy(item))
    }
    return filled as T
  }
  if (value !== null && typeof value === 'object') {
    return new Proxy(value, {
      get(target, prop, receiver): unknown {
        return fillOrganisationCopy(Reflect.get(target, prop, receiver))
      },
    })
  }
  return value
}

/** Copy with `{orgName}` filled from the current organisation name on each read. */
export const uiContent = fillOrganisationCopy(rawContent)
