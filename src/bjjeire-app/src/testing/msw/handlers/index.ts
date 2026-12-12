import { sharedHandlers } from './shared'
import { featureFlagsHandlers } from './feature-flags'
import { competitionsHandlers } from './competitions'
import { accountHandlers } from './account'
import { registrationsHandlers } from './registrations'
import { organisationHandlers } from './organisation'
import { staffHandlers } from './staff'

export { optionsPassthrough, sharedHandlers } from './shared'
export { defaultFeatureFlags, featureFlagsHandlers } from './feature-flags'
export { competitionsHandlers } from './competitions'
export { accountHandlers } from './account'
export { registrationsHandlers } from './registrations'
export { organisationHandlers } from './organisation'
export { staffHandlers } from './staff'

export const handlers = [
  ...sharedHandlers,
  ...featureFlagsHandlers,
  ...competitionsHandlers,
  ...accountHandlers,
  ...registrationsHandlers,
  ...organisationHandlers,
  ...staffHandlers,
]
