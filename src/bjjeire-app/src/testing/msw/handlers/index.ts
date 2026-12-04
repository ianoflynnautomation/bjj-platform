import { sharedHandlers } from './shared'
import { featureFlagsHandlers } from './feature-flags'
import { competitionsHandlers } from './competitions'
import { accountHandlers } from './account'
import { registrationsHandlers } from './registrations'

export { optionsPassthrough, sharedHandlers } from './shared'
export { defaultFeatureFlags, featureFlagsHandlers } from './feature-flags'
export { competitionsHandlers } from './competitions'
export { accountHandlers } from './account'
export { registrationsHandlers } from './registrations'

export const handlers = [
  ...sharedHandlers,
  ...featureFlagsHandlers,
  ...competitionsHandlers,
  ...accountHandlers,
  ...registrationsHandlers,
]
