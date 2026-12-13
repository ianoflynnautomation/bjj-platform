import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { featureDescription, featureName } from '@/config/content/features'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'
import {
  ALL_OFF,
  BOTH_ON,
  LAZY_PAGE,
  renderAdminRoute,
  seedCompetitionSummary,
  seedOrderSummary,
} from '@/features/admin/testing/admin-test-helpers'
import { createCompetitionAdminSummary } from '@/testing/factories/registration.factory'
import { createOrderAdminSummary } from '@/testing/factories/order.factory'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import { testApiUrl } from '@/testing/seed-helpers'
import type { FeatureSettingView, PresetResult } from '@/types/features'
import type { StaffRole } from '@/types/staff'

const copy = uiContent.featuresAdmin
const ADMIN = testApiUrl(API_ROUTES.featureAdmin)

function row(
  feature: string,
  overrides: Partial<FeatureSettingView> = {}
): FeatureSettingView {
  return {
    feature,
    descriptionKey: feature,
    entitled: true,
    scope: 'off',
    locationIds: [],
    agent: false,
    needs: [],
    version: 1,
    ...overrides,
  }
}

const CATALOGUE: FeatureSettingView[] = [
  row('Members', { follows: 'Gym', version: 4 }),
  row('Timetable', { follows: 'Gym', version: 4 }),
  row('Attendance'),
  row('BeltTracking'),
  row('Billing', { version: 2 }),
  row('Booking', { needs: ['Timetable'], version: 3 }),
  row('PointOfSale', { needs: ['Billing'] }),
  row('FacilityAccess', { needs: ['Attendance'] }),
  row('MemberApp'),
  row('Dashboard'),
  row('Reporting'),
  row('AttendanceAnalytics', { needs: ['Attendance'] }),
  row('RevenueForecasting', {
    entitled: false,
    needs: ['Billing'],
    version: 0,
  }),
  row('MemberInsights', { needs: ['Attendance'] }),
]

function seedCatalogue(rows: FeatureSettingView[] = CATALOGUE): void {
  server.use(http.get(ADMIN, () => HttpResponse.json(rows)))
}

describe('AdminFeaturesPage', () => {
  // #9200
  it('given an owner, when the features page opens, then each feature shows its description, plan, state and needs', async () => {
    signInAsStaff('OWNER')
    seedCatalogue()

    renderAdminRoute(paths.adminFeatures.path, ALL_OFF)

    const list = await screen.findByTestId(FeaturesTestIds.LIST, {}, LAZY_PAGE)
    const booking = within(list)
      .getAllByTestId(FeaturesTestIds.ROW)
      .find(item => item.getAttribute('data-feature') === 'Booking')
    const forecast = within(list)
      .getAllByTestId(FeaturesTestIds.ROW)
      .find(item => item.getAttribute('data-feature') === 'RevenueForecasting')

    expect(list).toHaveTextContent(featureDescription('Members'))
    expect(list).toHaveTextContent(featureDescription('MemberInsights'))
    expect(booking).toHaveTextContent(copy.included)
    expect(booking).toHaveTextContent(copy.off)
    expect(booking).toHaveTextContent(featureName('Timetable'))
    expect(forecast).toHaveTextContent(copy.notIncluded)
    expect(forecast).toHaveTextContent(featureName('Billing'))
    expect(
      within(list)
        .getAllByTestId(FeaturesTestIds.ROW)
        .map(item => item.getAttribute('data-feature'))
    ).not.toContain('Gym')
  })

  // #9201
  it('given an owner applies Essentials, when the change list is shown, then nothing is written until they confirm', async () => {
    signInAsStaff('OWNER')
    seedCatalogue()
    const posts: unknown[] = []
    const preview: PresetResult = {
      dryRun: true,
      changes: [
        { feature: 'Gym', scope: 'allLocations', locationIds: [] },
        { feature: 'Attendance', scope: 'allLocations', locationIds: [] },
        { feature: 'BeltTracking', scope: 'allLocations', locationIds: [] },
        { feature: 'Dashboard', scope: 'allLocations', locationIds: [] },
      ],
      impacts: [],
    }
    server.use(
      http.post(`${ADMIN}/preset`, async ({ request }) => {
        posts.push(await request.json())
        const body = posts[posts.length - 1] as { dryRun: boolean }
        return HttpResponse.json(
          body.dryRun ? preview : { ...preview, dryRun: false }
        )
      })
    )
    const { user } = renderAdminRoute(paths.adminFeatures.path, ALL_OFF)
    await screen.findByTestId(FeaturesTestIds.ROOT, {}, LAZY_PAGE)

    await user.click(screen.getByTestId(FeaturesTestIds.PRESET_ESSENTIALS))

    const changes = await screen.findByTestId(FeaturesTestIds.CHANGE_LIST)
    expect(changes).toHaveTextContent(featureName('Gym'))
    expect(changes).toHaveTextContent(featureName('Attendance'))
    expect(posts).toEqual([{ preset: 'essentials', dryRun: true }])

    await user.click(screen.getByTestId(FeaturesTestIds.CONFIRM))

    await waitFor(() =>
      expect(posts).toEqual([
        { preset: 'essentials', dryRun: true },
        { preset: 'essentials', dryRun: false, confirmImpact: true },
      ])
    )
  })

  // #9203
  it('given booking needs the timetable, when the owner switches booking on, then they can switch Gym on as well', async () => {
    signInAsStaff('OWNER')
    seedCatalogue()
    const puts: { feature: string; body: unknown }[] = []
    server.use(
      http.put(`${ADMIN}/:feature`, async ({ params, request }) => {
        const feature = String(params.feature)
        const body = await request.json()
        puts.push({ feature, body })
        const bookingAttempts = puts.filter(
          put => put.feature === 'Booking'
        ).length
        if (feature === 'Booking' && bookingAttempts === 1) {
          return HttpResponse.json(
            {
              type: 'urn:bjjeire:feature-needs',
              title: 'Conflict',
              status: 409,
              detail: 'Booking needs Timetable.',
              missing: ['Timetable'],
            },
            { status: 409 }
          )
        }
        return HttpResponse.json(
          row(feature, { scope: 'allLocations', version: 5 })
        )
      })
    )
    const { user } = renderAdminRoute(paths.adminFeatures.path, BOTH_ON)
    const list = await screen.findByTestId(FeaturesTestIds.LIST, {}, LAZY_PAGE)
    const booking = within(list)
      .getAllByTestId(FeaturesTestIds.ROW)
      .find(item => item.getAttribute('data-feature') === 'Booking')
    if (!booking) {
      throw new Error('Booking row missing')
    }

    await user.click(
      within(booking).getByRole('switch', {
        name: copy.switchOn.replace('{name}', featureName('Booking')),
      })
    )

    expect(
      await screen.findByTestId(FeaturesTestIds.NEEDS_OFFER)
    ).toHaveTextContent(featureName('Timetable'))
    await user.click(
      screen.getByRole('button', { name: copy.needsOffer.confirm })
    )

    await waitFor(() =>
      expect(puts.map(put => put.feature)).toEqual([
        'Booking',
        'Gym',
        'Booking',
      ])
    )
    expect(puts[1]?.body).toMatchObject({
      scope: 'allLocations',
      version: 4,
    })
  })

  // #9205
  it.each(['MANAGER', 'COACH', 'FRONT_DESK'] as const)(
    'given a %s, when the admin area opens, then the features tab is absent and the page is refused',
    async (role: StaffRole) => {
      signInAsStaff(role)
      seedOrderSummary(createOrderAdminSummary())
      seedCompetitionSummary(createCompetitionAdminSummary())

      const { unmount } = renderAdminRoute(paths.admin.path)
      await screen.findByTestId(AdminTestIds.OVERVIEW, {}, LAZY_PAGE)
      expect(
        screen.queryByTestId(AdminTestIds.TAB_FEATURES)
      ).not.toBeInTheDocument()
      unmount()

      renderAdminRoute(paths.adminFeatures.path)
      expect(
        await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
      ).toBeInTheDocument()
    }
  )
})
