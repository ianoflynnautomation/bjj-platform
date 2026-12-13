import { screen, waitFor, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'
import { StaffTestIds } from '@/constants/staffDataTestIds'
import {
  LAZY_PAGE,
  renderAdminRoute,
} from '@/features/admin/testing/admin-test-helpers'
import {
  seedCreateSupportGrant,
  seedEndSupportGrant,
  seedInvite,
  seedRemoveStaff,
  seedStaffLogins,
  seedSupportActions,
  seedSupportGrants,
  seedUpdateStaff,
} from '@/features/staff/testing/staff-test-helpers'
import {
  createStaffLogin,
  createSupportGrant,
  STAFF_TOKEN,
} from '@/testing/factories/staff.factory'
import { signInAsStaff } from '@/testing/staff-session'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'

const copy = uiContent.staff.admin
const support = uiContent.staff.support

const OWNER_LOGIN = createStaffLogin({
  id: '5af000000000000000000001',
  email: 'owner@bjjeire.test',
  displayName: 'Niamh Owner',
  role: 'OWNER',
  locationIds: [],
})

async function staffPage(): Promise<HTMLElement> {
  return screen.findByTestId(StaffTestIds.ROOT, {}, LAZY_PAGE)
}

describe('AdminStaffPage: staff logins (spec 007 slice 5)', () => {
  // #9101
  it('given an owner, when the staff page opens, then each login shows its role, locations and state', async () => {
    signInAsStaff('OWNER')
    const list = seedStaffLogins([
      OWNER_LOGIN,
      createStaffLogin({ state: 'INVITED' }),
    ])
    seedSupportGrants([])

    renderAdminRoute(paths.adminStaff.path)

    await staffPage()
    const rows = await screen.findAllByTestId(StaffTestIds.ROW)
    expect(rows[0]).toHaveTextContent('Niamh Owner')
    expect(rows[0]).toHaveTextContent(copy.everyLocation)
    expect(rows[1]).toHaveTextContent(uiContent.staff.roles.COACH)
    expect(rows[1]).toHaveTextContent(uiContent.staff.states.INVITED)
    expect(
      within(rows[1]).getByRole('button', { name: copy.reinvite })
    ).toBeInTheDocument()
    expect(list.authorization[0]).toBe(`Bearer ${STAFF_TOKEN}`)
  })

  // #9101
  it('given an owner, when they invite a coach for a location, then the email, role and location are sent and the invitation is confirmed', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    const invite = seedInvite(createStaffLogin({ state: 'INVITED' }))
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    await user.type(
      screen.getByLabelText(copy.form.email),
      'aoife@bjjeire.test'
    )
    await user.type(screen.getByLabelText(copy.form.displayName), 'Aoife')
    await user.selectOptions(screen.getByLabelText(copy.form.role), 'COACH')
    await user.click(await screen.findByRole('checkbox'))
    await user.click(screen.getByRole('button', { name: copy.form.invite }))

    expect(await screen.findByRole('status')).toHaveTextContent(copy.invited)
    expect(invite.bodies).toEqual([
      {
        email: 'aoife@bjjeire.test',
        displayName: 'Aoife',
        role: 'COACH',
        locationIds: [BOOTSTRAP_LOCATION_ID],
      },
    ])
  })

  // #9101
  it('given an invitation just sent, when the next one is refused, then only the refusal is shown', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    seedInvite(createStaffLogin({ state: 'INVITED' }))
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    async function inviteCoach(email: string): Promise<void> {
      await user.type(screen.getByLabelText(copy.form.email), email)
      await user.type(screen.getByLabelText(copy.form.displayName), 'Aoife')
      await user.selectOptions(screen.getByLabelText(copy.form.role), 'COACH')
      await user.click(await screen.findByRole('checkbox'))
      await user.click(screen.getByRole('button', { name: copy.form.invite }))
    }

    await inviteCoach('aoife@bjjeire.test')
    expect(await screen.findByRole('status')).toHaveTextContent(copy.invited)

    seedInvite({ status: 409, detail: 'This email already has a staff login.' })
    await inviteCoach('aoife@bjjeire.test')

    expect(await screen.findByRole('alert')).toBeInTheDocument()
    expect(screen.queryByText(copy.invited)).not.toBeInTheDocument()
  })

  // #9101
  it('given a coach with no location chosen, when the owner invites them, then the form asks for one and nothing is sent', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    const invite = seedInvite(createStaffLogin())
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    await user.type(screen.getByLabelText(copy.form.email), 'a@bjjeire.test')
    await user.type(screen.getByLabelText(copy.form.displayName), 'Aoife')
    await user.selectOptions(screen.getByLabelText(copy.form.role), 'COACH')
    await user.click(screen.getByRole('button', { name: copy.form.invite }))

    expect(
      await screen.findByText(copy.validation.locations)
    ).toBeInTheDocument()
    expect(invite.bodies).toHaveLength(0)
  })

  // #9104
  it('given the only owner, when they demote themself, then the API refusal is shown and the list is unchanged', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    const detail = 'An organisation keeps at least one owner.'
    const update = seedUpdateStaff(OWNER_LOGIN.id, {
      status: 409,
      type: 'urn:bjjeire:last-owner',
      detail,
    })
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    await user.click(await screen.findByRole('button', { name: copy.edit }))
    await user.selectOptions(screen.getByLabelText(copy.form.role), 'MANAGER')
    await user.click(await screen.findByRole('checkbox'))
    await user.click(screen.getByRole('button', { name: copy.form.save }))

    expect(
      await screen.findByTestId(StaffTestIds.FORM_ERROR)
    ).toHaveTextContent(detail)
    expect(update.bodies).toEqual([
      {
        displayName: 'Niamh Owner',
        role: 'MANAGER',
        locationIds: [BOOTSTRAP_LOCATION_ID],
        version: 0,
      },
    ])
  })

  // #9105
  it('given an owner, when they remove a staff login, then it is removed and they are told the sign-ins ended', async () => {
    signInAsStaff('OWNER')
    const coach = createStaffLogin()
    seedStaffLogins([OWNER_LOGIN, coach])
    seedSupportGrants([])
    const remove = seedRemoveStaff(coach.id)
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    const rows = await screen.findAllByTestId(StaffTestIds.ROW)
    await user.click(within(rows[1]).getByRole('button', { name: copy.remove }))

    expect(await screen.findByRole('status')).toHaveTextContent(copy.removed)
    expect(remove.authorization).toEqual([`Bearer ${STAFF_TOKEN}`])
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('AdminStaffPage: support access (#9106)', () => {
  // ds-allow-hardcode:end
  it('given an owner, when they give support access for 2 hours, then the operator, reason and hours are sent', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    const create = seedCreateSupportGrant(createSupportGrant())
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    await user.type(
      screen.getByLabelText(support.form.operatorEmail),
      'operator@platform.test'
    )
    await user.type(screen.getByLabelText(support.form.reason), 'Stripe setup')
    await user.click(screen.getByRole('button', { name: support.form.submit }))

    await waitFor(() =>
      expect(create.bodies).toEqual([
        {
          operatorEmail: 'operator@platform.test',
          reason: 'Stripe setup',
          hours: 2,
        },
      ])
    )
    expect(await screen.findByText(support.granted)).toBeInTheDocument()
  })

  it('given more than 8 hours, when the owner gives support access, then the form refuses it and nothing is sent', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    seedSupportGrants([])
    const create = seedCreateSupportGrant(createSupportGrant())
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    await user.type(
      screen.getByLabelText(support.form.operatorEmail),
      'operator@platform.test'
    )
    await user.type(screen.getByLabelText(support.form.reason), 'Help')
    await user.clear(screen.getByLabelText(support.form.hours))
    await user.type(screen.getByLabelText(support.form.hours), '9')
    await user.click(screen.getByRole('button', { name: support.form.submit }))

    expect(
      await screen.findByText(support.validation.hours)
    ).toBeInTheDocument()
    expect(create.bodies).toHaveLength(0)
  })

  it('given live support access, when the owner ends it and opens what was done, then it ends and the requests are listed', async () => {
    signInAsStaff('OWNER')
    seedStaffLogins([OWNER_LOGIN])
    const grant = createSupportGrant()
    seedSupportGrants([grant])
    const end = seedEndSupportGrant({
      ...grant,
      live: false,
      endedAt: '2026-05-31T10:00:00Z',
    })
    seedSupportActions(grant.id, [
      {
        at: '2026-05-31T09:30:00Z',
        action: 'SupportRequest',
        entityType: 'GET /api/v1/order/admin',
        entityId: null,
      },
    ])
    const { user } = renderAdminRoute(paths.adminStaff.path)
    await staffPage()

    const row = await screen.findByTestId(StaffTestIds.SUPPORT_ROW)
    await user.click(within(row).getByRole('button', { name: support.end }))
    await user.click(
      within(row).getByRole('button', { name: support.showActions })
    )

    await waitFor(() => expect(end.bodies).toHaveLength(1))
    expect(
      await screen.findByTestId(StaffTestIds.SUPPORT_ACTIONS)
    ).toHaveTextContent('GET /api/v1/order/admin')
  })

  // #9106 (FR-006: support access leaves no standing login behind)
  it('given an operator acting under support access, when the staff page opens, then they see the logins but cannot invite, edit or remove anyone', async () => {
    signInAsStaff('OWNER', {
      support: true,
      supportEndsAt: '2026-05-31T11:00:00Z',
    })
    seedStaffLogins([OWNER_LOGIN, createStaffLogin({ state: 'INVITED' })])

    renderAdminRoute(paths.adminStaff.path)

    await staffPage()
    expect(await screen.findAllByTestId(StaffTestIds.ROW)).toHaveLength(2)
    expect(screen.getByText(copy.supportReadOnly)).toBeInTheDocument()
    expect(screen.queryByTestId(StaffTestIds.EDIT)).not.toBeInTheDocument()
    expect(screen.queryByTestId(StaffTestIds.REMOVE)).not.toBeInTheDocument()
    expect(screen.queryByTestId(StaffTestIds.REINVITE)).not.toBeInTheDocument()
    expect(screen.queryByTestId(StaffTestIds.FORM)).not.toBeInTheDocument()
  })

  it('given an operator acting under support access, when the staff page opens, then support access cannot be given or ended', async () => {
    signInAsStaff('OWNER', {
      support: true,
      supportEndsAt: '2026-05-31T11:00:00Z',
    })
    seedStaffLogins([OWNER_LOGIN])

    renderAdminRoute(paths.adminStaff.path)

    await staffPage()
    expect(screen.queryByTestId(StaffTestIds.SUPPORT)).not.toBeInTheDocument()
    expect(screen.getByTestId(AdminTestIds.TAB_STAFF)).toBeInTheDocument()
  })
})
