import { sharedHandlers } from './shared'
import { featureFlagsHandlers } from './feature-flags'
import { gymsHandlers } from './gyms'
import { bjjEventsHandlers } from './bjj-events'
import { competitionsHandlers } from './competitions'
import { bjjEireCompetitionsHandlers } from './bjjeire-competitions'
import { accountHandlers } from './account'
import { registrationsHandlers } from './registrations'

export { optionsPassthrough, sharedHandlers } from './shared'
export { defaultFeatureFlags, featureFlagsHandlers } from './feature-flags'
export { gymsHandlers } from './gyms'
export { bjjEventsHandlers } from './bjj-events'
export { competitionsHandlers } from './competitions'
export { bjjEireCompetitionsHandlers } from './bjjeire-competitions'
export { accountHandlers } from './account'
export { registrationsHandlers } from './registrations'

export const handlers = [
  ...sharedHandlers,
  ...featureFlagsHandlers,
  ...gymsHandlers,
  ...bjjEventsHandlers,
  ...competitionsHandlers,
  ...bjjEireCompetitionsHandlers,
  ...accountHandlers,
  ...registrationsHandlers,
]
