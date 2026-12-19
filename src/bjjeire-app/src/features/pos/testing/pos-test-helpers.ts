import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import { server } from '@/testing/msw/server'
import { testApiUrl } from '@/testing/seed-helpers'
import { createGymPage, createMember } from '@/testing/factories/gym.factory'
import { createCatalogue, createTillDay } from '@/testing/factories/pos.factory'
import type { PosCatalogueDto, TillDayDto } from '@/types/pos'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

export const LOCATION_FLAGS_API = testApiUrl(API_ROUTES.featureFlagsLocations)
export const POS_ADMIN_API = testApiUrl(API_ROUTES.posAdmin)
export const MEMBER_ADMIN_API = testApiUrl(API_ROUTES.memberAdmin)

/** Point of sale is on at the bootstrap location, with its catalogue, members and today's till. */
export function seedTill(
  catalogue: PosCatalogueDto = createCatalogue(),
  day: TillDayDto = createTillDay()
): void {
  server.use(
    http.get(LOCATION_FLAGS_API, () =>
      HttpResponse.json({
        [BOOTSTRAP_LOCATION_ID]: {
          Gym: true,
          Billing: true,
          PointOfSale: true,
        },
      })
    ),
    http.get(`${POS_ADMIN_API}/catalogue`, () => HttpResponse.json(catalogue)),
    http.get(`${POS_ADMIN_API}/till-day`, () => HttpResponse.json(day)),
    http.get(MEMBER_ADMIN_API, () =>
      HttpResponse.json(createGymPage([createMember()]))
    )
  )
}
