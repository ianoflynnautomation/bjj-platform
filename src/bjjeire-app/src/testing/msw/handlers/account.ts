import { http, HttpResponse } from 'msw'
import { API_ROUTES } from '@/config/api-routes'
import {
  createCompetitorHistory,
  createUnsavedAccount,
} from '../../factories/account.factory'

/** A signed-in competitor with no profile yet and no medals. */
export const accountHandlers = [
  http.get(`*${API_ROUTES.account}/me/competitions`, () =>
    HttpResponse.json(createCompetitorHistory())
  ),
  http.get(`*${API_ROUTES.account}/me`, () =>
    HttpResponse.json(createUnsavedAccount('competitor@example.test'))
  ),
]
