import { PactV4, SpecificationVersion } from '@pact-foundation/pact'
import path from 'node:path'

/** SPA consumer. A later service that calls another service uses its own consumer name. */
export const CONSUMER_NAME = 'BjjEireWeb'
/** This API. A split service uses the name of that service as the provider. */
export const PROVIDER_NAME = 'BjjEireApi'

export function createPact(): PactV4 {
  return new PactV4({
    consumer: CONSUMER_NAME,
    provider: PROVIDER_NAME,
    dir: path.resolve(process.cwd(), 'pacts'),
    spec: SpecificationVersion.SPECIFICATION_VERSION_V4,
    logLevel: 'warn',
  })
}
