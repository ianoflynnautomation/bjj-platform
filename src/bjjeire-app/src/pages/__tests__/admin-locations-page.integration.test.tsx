import { signInAsStaff } from '@/testing/staff-session'
import { screen, within } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { OrganisationTestIds } from '@/constants/organisationDataTestIds'
import AdminLocationsPage from '@/pages/AdminLocationsPage'
import {
  createLocation,
  createPaginatedLocations,
} from '@/testing/factories/location.factory'
import { server } from '@/testing/msw/server'
import { renderWithProviders } from '@/testing/render-utils'
import { testApiUrl } from '@/testing/seed-helpers'
import type { CreateLocationCommand } from '@/types/organisation'

const copy = uiContent.organisation
const LOCATIONS = testApiUrl(`${API_ROUTES.organisationAdmin}/location`)

function signedIn(): void {
  signInAsStaff()
}

describe('AdminLocationsPage', () => {
  // #9110
  it('given a signed-in owner, when they add a location, then it is listed with its place, zone and currency', async () => {
    signedIn()
    const stored = [createLocation()]
    const sent: CreateLocationCommand[] = []
    server.use(
      http.get(LOCATIONS, () =>
        HttpResponse.json(createPaginatedLocations(stored))
      ),
      http.post(LOCATIONS, async ({ request }) => {
        const command = (await request.json()) as CreateLocationCommand
        sent.push(command)
        const created = createLocation({
          id: 'dddddddddddddddddddddddd',
          name: command.name,
          address: command.address,
          timeZone: command.timeZone,
          currency: command.currency,
          version: 0,
        })
        stored.push(created)
        return HttpResponse.json(created, { status: 201 })
      })
    )
    const { user } = renderWithProviders(<AdminLocationsPage />, {
      initialRoutes: [paths.adminLocations.path],
      featureFlags: { Competitions: true },
    })

    expect(
      await screen.findByRole('heading', { name: copy.heading })
    ).toBeInTheDocument()
    const list = await screen.findByTestId(OrganisationTestIds.LIST)
    expect(within(list).getByText('BJJ Éire')).toBeInTheDocument()

    await user.type(screen.getByLabelText(copy.form.name), 'Cork Gym')
    await user.type(screen.getByLabelText(copy.form.street), '2 Dock Road')
    await user.type(screen.getByLabelText(copy.form.postcode), 'T12')
    await user.type(screen.getByLabelText(copy.form.city), 'Cork')
    await user.type(screen.getByLabelText(copy.form.country), 'ie')
    await user.type(screen.getByLabelText(copy.form.timeZone), 'Europe/Dublin')
    await user.type(screen.getByLabelText(copy.form.currency), 'eur')
    await user.click(screen.getByRole('button', { name: copy.add.submit }))

    expect(await screen.findByText('Cork Gym')).toBeInTheDocument()
    expect(sent).toEqual([
      {
        name: 'Cork Gym',
        address: {
          street: '2 Dock Road',
          postcode: 'T12',
          city: 'Cork',
          region: null,
          country: 'IE',
        },
        timeZone: 'Europe/Dublin',
        currency: 'EUR',
      },
    ])
    expect(within(list).getByText(/Cork, IE/)).toBeInTheDocument()
  })

  // #9110: the API is the rule; each field it refuses says what to enter.
  it('given values the API refuses, when an owner adds a location, then each field says what is wrong', async () => {
    signedIn()
    server.use(
      http.get(LOCATIONS, () =>
        HttpResponse.json(createPaginatedLocations([createLocation()]))
      ),
      http.post(LOCATIONS, () =>
        HttpResponse.json(
          {
            detail:
              "One or more validation errors occurred. Please see the 'errors' property for details.",
            errors: [
              { field: 'Address.Country', message: 'must be a country code' },
              { field: 'TimeZone', message: 'must be a time zone' },
              { field: 'Currency', message: 'must be a currency code' },
            ],
          },
          { status: 400 }
        )
      )
    )
    const { user } = renderWithProviders(<AdminLocationsPage />, {
      initialRoutes: [paths.adminLocations.path],
      featureFlags: { Competitions: true },
    })
    await screen.findByTestId(OrganisationTestIds.LIST)

    await user.type(screen.getByLabelText(copy.form.name), 'Tokyo Gym')
    await user.type(screen.getByLabelText(copy.form.street), '1 Street')
    await user.type(screen.getByLabelText(copy.form.postcode), '100')
    await user.type(screen.getByLabelText(copy.form.city), 'Tokyo')
    await user.type(screen.getByLabelText(copy.form.country), 'ZZ')
    await user.type(screen.getByLabelText(copy.form.timeZone), 'Mars/Base')
    await user.type(screen.getByLabelText(copy.form.currency), 'JPY')
    await user.click(screen.getByRole('button', { name: copy.add.submit }))

    expect(
      await screen.findByText(copy.validation.countryUnknown)
    ).toBeInTheDocument()
    expect(
      screen.getByText(copy.validation.timeZoneUnknown)
    ).toBeInTheDocument()
    expect(
      screen.getByText(copy.validation.currencyUnsupported)
    ).toBeInTheDocument()
    expect(screen.getByLabelText(copy.form.currency)).toBeInvalid()
    expect(screen.queryByText(/'errors' property/)).not.toBeInTheDocument()

    // A corrected field stays corrected, even when another field stops the next save.
    const currency = screen.getByLabelText(copy.form.currency)
    await user.clear(currency)
    await user.type(currency, 'USD')
    await user.clear(screen.getByLabelText(copy.form.name))
    await user.click(screen.getByRole('button', { name: copy.add.submit }))
    expect(
      await screen.findByText(copy.validation.nameRequired)
    ).toBeInTheDocument()
    expect(currency).toBeValid()
  })

  // #9110: the API's limits, said before the save is sent.
  it('given address parts longer than the API allows, when an owner adds a location, then each field gives its limit', async () => {
    signedIn()
    server.use(
      http.get(LOCATIONS, () =>
        HttpResponse.json(createPaginatedLocations([createLocation()]))
      )
    )
    const { user } = renderWithProviders(<AdminLocationsPage />, {
      initialRoutes: [paths.adminLocations.path],
      featureFlags: { Competitions: true },
    })
    await screen.findByTestId(OrganisationTestIds.LIST)

    await user.click(screen.getByLabelText(copy.form.street))
    await user.paste('s'.repeat(121))
    await user.click(screen.getByLabelText(copy.form.postcode))
    await user.paste('p'.repeat(17))
    await user.click(screen.getByLabelText(copy.form.city))
    await user.paste('c'.repeat(81))
    await user.click(screen.getByLabelText(copy.form.region))
    await user.paste('r'.repeat(81))
    await user.click(screen.getByRole('button', { name: copy.add.submit }))

    for (const message of [
      'Enter a street of up to 120 characters.',
      'Enter a postcode of up to 16 characters.',
      'Enter a city of up to 80 characters.',
      'Enter a region of up to 80 characters, or leave it empty.',
    ]) {
      expect(await screen.findByText(message)).toBeInTheDocument()
    }
  })

  // #9110: the API's page maximum is 100 locations, open and closed.
  it('given more locations than one page holds, when the page opens, then every location is listed', async () => {
    signedIn()
    const pages = [
      createLocation({ id: 'a'.repeat(24), name: 'Athlone Gym' }),
      createLocation({ id: 'e'.repeat(24), name: 'Waterford Gym' }),
    ]
    server.use(
      http.get(LOCATIONS, ({ request }) => {
        const page = Number(new URL(request.url).searchParams.get('page'))
        const body = createPaginatedLocations([pages[page - 1]])
        return HttpResponse.json({
          ...body,
          pagination: {
            ...body.pagination,
            currentPage: page,
            totalItems: 2,
            totalPages: 2,
            hasNextPage: page < 2,
          },
        })
      })
    )
    renderWithProviders(<AdminLocationsPage />, {
      initialRoutes: [paths.adminLocations.path],
      featureFlags: { Competitions: true },
    })

    const list = await screen.findByTestId(OrganisationTestIds.LIST)
    expect(within(list).getByText('Athlone Gym')).toBeInTheDocument()
    expect(within(list).getByText('Waterford Gym')).toBeInTheDocument()
  })
})
