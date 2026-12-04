import { api } from '@/lib/api-client'
import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import type { AcademySuggestionDto } from '@/types/bjjeire-competitions'

/** Academy names already shown on confirmed sign-ups that contain `q` (spec 006, #9013). */
export const getAcademySuggestions = (
  q: string
): Promise<AcademySuggestionDto[]> =>
  api.get(API_RESOURCE_ROUTES.academySuggestions, { params: { q } })
