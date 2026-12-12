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
})
