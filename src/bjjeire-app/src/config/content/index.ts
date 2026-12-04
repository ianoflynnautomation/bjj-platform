import { shared } from './shared'
import { competitions } from './competitions'
import { shop } from './shop'
import { directoryClosed } from './directory-closed'
import { merch, merchAdmin } from './merch'
import { brand, navigation, footer } from './layout'
import { about } from './about'
import { supportModal } from './support'
import { competition, competitionAdmin } from './competition'
import { account } from './account'
import { registrations } from './registrations'
import { admin } from './admin'
import { accountAdmin } from './account-admin'

export const uiContent = {
  shared,
  competitions,
  shop,
  directoryClosed,
  merch,
  merchAdmin,
  brand,
  navigation,
  footer,
  about,
  supportModal,
  competition,
  competitionAdmin,
  account,
  registrations,
  admin,
  accountAdmin,
} as const
