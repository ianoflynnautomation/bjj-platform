import { shared } from './shared'
import { events } from './events'
import { gyms } from './gyms'
import { competitions } from './competitions'
import { shop } from './shop'
import { merch, merchAdmin } from './merch'
import { brand, navigation, footer } from './layout'
import { about } from './about'
import { supportModal } from './support'
import {
  bjjEireCompetitions,
  bjjEireCompetitionAdmin,
} from './bjjeire-competitions'
import { account } from './account'
import { registrations } from './registrations'
import { admin } from './admin'
import { accountAdmin } from './account-admin'

export const uiContent = {
  shared,
  events,
  gyms,
  competitions,
  shop,
  merch,
  merchAdmin,
  brand,
  navigation,
  footer,
  about,
  supportModal,
  bjjEireCompetitions,
  bjjEireCompetitionAdmin,
  account,
  registrations,
  admin,
  accountAdmin,
} as const
