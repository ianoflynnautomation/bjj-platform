import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type { PaginatedResponse } from '@/types/common'
import type {
  CreateLocationCommand,
  LocationDto,
  OnboardingLinkDto,
  PaymentSettingsDto,
  SwitchPaymentModeCommand,
  UpdateLocationCommand,
} from '@/types/organisation'

const locations = `${API_RESOURCE_ROUTES.organisationAdmin}/location`

const locationPage = (page: number): Promise<PaginatedResponse<LocationDto>> =>
  api.get(locations, { params: { page, pageSize: 100 } })

/** Every location, open and closed: 100 is the API's page maximum, so later pages are read too. */
export async function getLocations(): Promise<PaginatedResponse<LocationDto>> {
  const first = await locationPage(1)
  const data = [...first.data]
  let { pagination } = first
  while (pagination.hasNextPage) {
    const next = await locationPage(pagination.currentPage + 1)
    data.push(...next.data)
    pagination = next.pagination
  }
  return { data, pagination }
}

export const createLocation = (
  command: CreateLocationCommand
): Promise<LocationDto> => api.post(locations, command)

export const updateLocation = (
  id: string,
  command: UpdateLocationCommand
): Promise<LocationDto> =>
  api.put(`${locations}/${encodeURIComponent(id)}`, command)

export const closeLocation = (
  id: string,
  version: number
): Promise<LocationDto> =>
  api.post(`${locations}/${encodeURIComponent(id)}/close`, { version })

const payments = `${API_RESOURCE_ROUTES.organisationAdmin}/payments`

/** Where takings are paid and how far each account has got (spec 007 slice 6). */
export const getPaymentSettings = (): Promise<PaymentSettingsDto> =>
  api.get(payments)

/** Stripe's onboarding page for the central account (null) or a location's. */
export const startOnboarding = (
  locationId: string | null
): Promise<OnboardingLinkDto> =>
  api.post(`${payments}/onboarding`, { locationId })

export const switchPaymentMode = (
  command: SwitchPaymentModeCommand
): Promise<PaymentSettingsDto> => api.put(`${payments}/mode`, command)
