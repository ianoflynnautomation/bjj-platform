import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import {
  createLocation,
  createPaginatedLocations,
} from '../../factories/location.factory'

/** One open Irish location, so a competition or product form can file under it. */
export const organisationHandlers = [
  http.get(`*${API_ROUTES.organisationAdmin}/location`, () =>
    HttpResponse.json(createPaginatedLocations([createLocation()]))
  ),
]
