import { http, HttpResponse } from 'msw'
import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { API_ROUTES } from '@/config/api-routes'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { GymTestIds } from '@/constants/gymDataTestIds'
import {
  ALL_OFF,
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import type { FeatureFlagsMap } from '@/features/feature-flags'
import { server } from '@/testing/msw/server'
import { signInAsStaff } from '@/testing/staff-session'
import { testApiUrl } from '@/testing/seed-helpers'
import {
  createBeltSystem,
  createGymPage,
  createMember,
  createMemberBelts,
  createMembership,
  createPromotion,
  createRankRequirement,
  createReadiness,
} from '@/testing/factories/gym.factory'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'
import type {
  RecordPromotionCommand,
  SaveBeltSystemCommand,
  SaveRankRequirementCommand,
} from '@/types/belts'

const BELTS_ON: FeatureFlagsMap = {
  ...ALL_OFF,
  Gym: true,
  BeltTracking: true,
}
const copy = uiContent.gym
const { tabs } = uiContent.admin
const BELT_ADMIN = testApiUrl(API_ROUTES.beltAdmin)
const adult = createBeltSystem()
const aoife = createMember()

function seedSystems(): void {
  server.use(
    http.get(`${BELT_ADMIN}/system`, () => HttpResponse.json([adult])),
    http.get(`${BELT_ADMIN}/requirement`, () =>
      HttpResponse.json([createRankRequirement()])
    )
  )
}

function seedReadiness(): void {
  server.use(
    http.get(`${BELT_ADMIN}/readiness`, () =>
      HttpResponse.json([createReadiness()])
    )
  )
}

// ds-allow-hardcode:start: issue numbers in test titles, not colours
describe('admin belt pages', () => {
  it('#9230 given Belt tracking is on, when an owner opens belts, then the system, its requirement and both belt tabs are shown', async () => {
    signInAsStaff('OWNER')
    seedSystems()

    renderAdminRoute(paths.adminBelts.path, BELTS_ON)

    const system = await screen.findByTestId(
      GymTestIds.BELT_SYSTEM,
      {},
      LAZY_PAGE
    )
    expect(within(system).getByLabelText(copy.belts.systemName)).toHaveValue(
      'Adult'
    )
    const requirements = await within(system).findByRole('list', {
      name: copy.belts.requirements.heading,
    })
    expect(
      await within(requirements).findByText(copy.rank.step('Blue', 1))
    ).toBeInTheDocument()
    expect(screen.getByRole('link', { name: tabs.belts })).toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: tabs.readiness })
    ).toBeInTheDocument()
  })

  it('#9230 given an owner, when they rename a rank and save, then the whole system is sent with the version they read', async () => {
    signInAsStaff('OWNER')
    seedSystems()
    const sent: SaveBeltSystemCommand[] = []
    server.use(
      http.put(`${BELT_ADMIN}/system/${adult.id}`, async ({ request }) => {
        const body = (await request.json()) as SaveBeltSystemCommand
        sent.push(body)
        return HttpResponse.json({ ...adult, ...body, version: 1 })
      })
    )

    const { user } = renderAdminRoute(paths.adminBelts.path, BELTS_ON)

    const system = await screen.findByTestId(
      GymTestIds.BELT_SYSTEM,
      {},
      LAZY_PAGE
    )
    const blue = within(system).getByLabelText(copy.belts.rankName('Blue'))
    await user.clear(blue)
    await user.type(blue, 'Blue belt')
    await user.click(within(system).getByTestId(GymTestIds.BELT_SYSTEM_SAVE))

    expect(await within(system).findByRole('status')).toHaveTextContent(
      copy.belts.saved
    )
    expect(sent).toHaveLength(1)
    expect(sent[0]?.version).toBe(0)
    expect(sent[0]?.ranks.map(rank => rank.name)).toEqual([
      'White',
      'Blue belt',
      'Black',
    ])
    expect(sent[0]?.locationIds).toEqual([BOOTSTRAP_LOCATION_ID])
  })

  it('#9230 given an owner, when they set a requirement, then the step and the numbers are sent', async () => {
    signInAsStaff('OWNER')
    seedSystems()
    const sent: SaveRankRequirementCommand[] = []
    server.use(
      http.put(`${BELT_ADMIN}/requirement`, async ({ request }) => {
        const body = (await request.json()) as SaveRankRequirementCommand
        sent.push(body)
        return HttpResponse.json(createRankRequirement(body))
      })
    )

    const { user } = renderAdminRoute(paths.adminBelts.path, BELTS_ON)

    const form = await screen.findByTestId(
      GymTestIds.REQUIREMENT_FORM,
      {},
      LAZY_PAGE
    )
    await user.selectOptions(
      within(form).getByLabelText(copy.belts.requirements.step),
      'blue:2'
    )
    await user.type(
      within(form).getByLabelText(copy.belts.requirements.minClasses),
      '40'
    )
    await user.click(
      within(form).getByRole('button', {
        name: copy.belts.requirements.save,
      })
    )

    expect(await within(form).findByRole('status')).toHaveTextContent(
      copy.belts.requirements.saved
    )
    expect(sent).toEqual([
      {
        beltSystemId: adult.id,
        toRank: 'blue',
        toStripes: 2,
        minClasses: 40,
      },
    ])
  })

  it('#9230 given a coach, when they open belts, then set-up is not allowed and only readiness is offered', async () => {
    signInAsStaff('COACH')
    seedSystems()

    renderAdminRoute(paths.adminBelts.path, BELTS_ON)

    expect(
      await screen.findByTestId(AdminTestIds.NOT_ALLOWED, {}, LAZY_PAGE)
    ).toBeInTheDocument()
    expect(
      screen.queryByRole('link', { name: tabs.belts })
    ).not.toBeInTheDocument()
    expect(
      screen.getByRole('link', { name: tabs.readiness })
    ).toBeInTheDocument()
  })

  it('#9231 #9232 given a ready member, when a coach records the promotion, then it is sent for the next step at the chosen location', async () => {
    signInAsStaff('COACH')
    seedReadiness()
    const sent: RecordPromotionCommand[] = []
    server.use(
      http.post(`${BELT_ADMIN}/promotion`, async ({ request }) => {
        const body = (await request.json()) as RecordPromotionCommand
        sent.push(body)
        return HttpResponse.json(createPromotion(), { status: 201 })
      })
    )

    const { user } = renderAdminRoute(paths.adminBeltsReadiness.path, BELTS_ON)

    const list = await screen.findByTestId(GymTestIds.READINESS, {}, LAZY_PAGE)
    const row = await within(list).findByTestId(GymTestIds.READINESS_ROW)
    expect(within(row).getByText('Aoife Byrne')).toBeInTheDocument()
    expect(
      within(row).getByText(copy.rank.check.minClasses(30, 30))
    ).toBeInTheDocument()
    await user.click(
      within(row).getByRole('button', {
        name: copy.readiness.promote(copy.rank.step('Blue', 1)),
      })
    )
    const dialog = await screen.findByTestId(GymTestIds.PROMOTION_DIALOG)
    await user.click(within(dialog).getByTestId(GymTestIds.PROMOTION_CONFIRM))

    expect(
      await screen.findByTestId(GymTestIds.PROMOTION_RESULT)
    ).toHaveTextContent(copy.readiness.recorded('Aoife Byrne'))
    expect(sent).toHaveLength(1)
    expect(sent[0]).toMatchObject({
      memberId: aoife.id,
      beltSystemId: adult.id,
      toRank: 'blue',
      toStripes: 1,
      locationId: BOOTSTRAP_LOCATION_ID,
    })
  })

  it('#9232 given someone recorded the promotion first, when a coach confirms it, then they are told it was already recorded and the list reloads without them', async () => {
    signInAsStaff('MANAGER')
    let promoted = false
    server.use(
      http.get(`${BELT_ADMIN}/readiness`, () =>
        HttpResponse.json(promoted ? [] : [createReadiness()])
      ),
      http.post(`${BELT_ADMIN}/promotion`, () => {
        promoted = true
        return HttpResponse.json(
          { type: 'urn:bjjeire:promotion-exists', status: 409 },
          { status: 409 }
        )
      })
    )

    const { user } = renderAdminRoute(paths.adminBeltsReadiness.path, BELTS_ON)

    const list = await screen.findByTestId(GymTestIds.READINESS, {}, LAZY_PAGE)
    await user.click(await within(list).findByTestId(GymTestIds.PROMOTE))
    await user.click(await screen.findByTestId(GymTestIds.PROMOTION_CONFIRM))

    expect(await screen.findByRole('alert')).toHaveTextContent(
      copy.readiness.alreadyRecorded
    )
    expect(
      await within(list).findByText(copy.readiness.empty)
    ).toBeInTheDocument()
    expect(
      within(list).queryByTestId(GymTestIds.READINESS_ROW)
    ).not.toBeInTheDocument()
  })

  it('#9232 given a promoted member, when staff open the member, then the rank and the promotion with its date and coach are shown', async () => {
    signInAsStaff('FRONT_DESK')
    server.use(
      http.get(`${testApiUrl(API_ROUTES.memberAdmin)}/${aoife.id}`, () =>
        HttpResponse.json(aoife)
      ),
      http.get(testApiUrl(API_ROUTES.membershipAdmin), () =>
        HttpResponse.json(createGymPage([createMembership()]))
      ),
      http.get(testApiUrl(API_ROUTES.featureFlagsLocations), () =>
        HttpResponse.json({
          [BOOTSTRAP_LOCATION_ID]: { Gym: true, BeltTracking: true },
        })
      ),
      http.get(`${BELT_ADMIN}/member/${aoife.id}`, () =>
        HttpResponse.json(createMemberBelts())
      )
    )

    renderAdminRoute(paths.adminMember.getHref(aoife.id), BELTS_ON)

    const belts = await screen.findByTestId(
      GymTestIds.MEMBER_BELTS,
      {},
      LAZY_PAGE
    )
    const ranks = await within(belts).findByRole('list', {
      name: copy.memberBelts.heading,
    })
    expect(ranks).toHaveTextContent(`Adult: ${copy.rank.step('Blue', 1)}`)
    const promotion = await within(belts).findByTestId(GymTestIds.PROMOTION_ROW)
    await waitFor(() => {
      expect(promotion).toHaveTextContent('Colm Coach')
    })
    expect(promotion).toHaveTextContent('31 May 2026')
  })
})
// ds-allow-hardcode:end
