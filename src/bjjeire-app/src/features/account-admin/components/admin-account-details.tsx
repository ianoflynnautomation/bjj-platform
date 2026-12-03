import type { JSX, ReactNode } from 'react'
import { uiContent } from '@/config/ui-content'
import { AccountAdminTestIds } from '@/constants/accountDataTestIds'
import { formatPrice } from '@/features/merch/utils/merch-format'
import { formatDate } from '@/utils/date-utils'
import { formatDublinDateTime } from '@/utils/dublin-time'
import type { AdminAccountDto, PostalAddressDto } from '@/types/account'

const copy = uiContent.accountAdmin
const { genders, belts } = uiContent.bjjEireCompetitions

interface FieldProps {
  label: string
  children: ReactNode
}

/** One labelled value; a value the holder never gave reads "Not given", never a blank. */
const Field = function Field({ label, children }: FieldProps): JSX.Element {
  const empty = children === null || children === undefined || children === ''
  return (
    <div className="grid gap-1 sm:grid-cols-[10rem_1fr]">
      <dt className="text-sm font-semibold text-fg-subtle">{label}</dt>
      <dd className={empty ? 'text-sm text-fg-subtle' : 'text-sm text-fg'}>
        {empty ? copy.competitor.notGiven : children}
      </dd>
    </div>
  )
}

function addressText(address: PostalAddressDto | null | undefined): string {
  if (!address) {
    return ''
  }
  return [
    address.street,
    address.postcode,
    address.city,
    address.region,
    address.country,
  ]
    .filter(Boolean)
    .join(', ')
}

interface AdminAccountDetailsProps {
  account: AdminAccountDto
}

/**
 * What the organiser sees of an account (#7030): details, competitor details,
 * sign-ups and linked orders. Read-only: nothing here changes the account
 * (#7032).
 */
export const AdminAccountDetails = function AdminAccountDetails({
  account,
}: AdminAccountDetailsProps): JSX.Element {
  const details = account.competitorDetails
  const name = [account.firstName, account.lastName].filter(Boolean).join(' ')
  const signUps = account.signUps ?? []
  const orders = account.orders ?? []

  return (
    <div className="space-y-6">
      <section aria-labelledby="account-admin-details" className="space-y-3">
        <h2 id="account-admin-details" className="text-lg font-bold text-fg">
          {copy.details.heading}
        </h2>
        <dl className="space-y-2">
          <Field label={copy.details.email}>{account.email}</Field>
          <Field label={copy.details.name}>{name}</Field>
          <Field label={copy.details.created}>
            {formatDublinDateTime(account.createdAt)}
          </Field>
          <Field label={copy.details.lastSignIn}>
            {formatDublinDateTime(account.lastSignInAt) || copy.details.never}
          </Field>
        </dl>
        <p className="text-sm text-fg-subtle">{copy.details.readOnly}</p>
      </section>

      <section aria-labelledby="account-admin-competitor" className="space-y-3">
        <h2 id="account-admin-competitor" className="text-lg font-bold text-fg">
          {copy.competitor.heading}
        </h2>
        {details ? (
          <dl className="space-y-2">
            <Field label={copy.competitor.dateOfBirth}>
              {details.dateOfBirth ? formatDate(details.dateOfBirth) : ''}
            </Field>
            <Field label={copy.competitor.gender}>
              {details.gender ? genders[details.gender] : ''}
            </Field>
            <Field label={copy.competitor.belt}>
              {details.belt ? belts[details.belt] : ''}
            </Field>
            <Field label={copy.competitor.nationality}>
              {details.nationality}
            </Field>
            <Field label={copy.competitor.academy}>
              {details.academy?.name}
            </Field>
            <Field label={copy.competitor.affiliation}>
              {details.affiliation}
            </Field>
            <Field label={copy.competitor.phone}>{details.phone}</Field>
            <Field label={copy.competitor.address}>
              {addressText(details.address)}
            </Field>
          </dl>
        ) : (
          <p className="text-sm text-fg-subtle">{copy.competitor.none}</p>
        )}
      </section>

      <section aria-labelledby="account-admin-sign-ups" className="space-y-3">
        <h2 id="account-admin-sign-ups" className="text-lg font-bold text-fg">
          {copy.signUps.heading}
        </h2>
        {signUps.length === 0 ? (
          <p className="text-sm text-fg-subtle">{copy.signUps.none}</p>
        ) : (
          <ul className="divide-y divide-hairline">
            {signUps.map(signUp => (
              <li
                key={signUp.id}
                className="flex flex-wrap justify-between gap-2 py-2 text-sm"
                data-testid={AccountAdminTestIds.SIGN_UP_ROW}
              >
                <span className="font-semibold text-fg">
                  {signUp.competitionName ?? copy.signUps.unknownCompetition}
                </span>
                <span className="text-fg-subtle">
                  {signUp.competitionDate
                    ? formatDate(signUp.competitionDate)
                    : ''}
                </span>
                <span className="text-fg">
                  {signUp.status ? copy.signUps.status[signUp.status] : ''}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section aria-labelledby="account-admin-orders" className="space-y-3">
        <h2 id="account-admin-orders" className="text-lg font-bold text-fg">
          {copy.orders.heading}
        </h2>
        {orders.length === 0 ? (
          <p className="text-sm text-fg-subtle">{copy.orders.none}</p>
        ) : (
          <ul className="divide-y divide-hairline">
            {orders.map(order => (
              <li
                key={order.id}
                className="flex flex-wrap justify-between gap-2 py-2 text-sm"
                data-testid={AccountAdminTestIds.ORDER_ROW}
              >
                <span className="font-semibold text-fg">{order.number}</span>
                <span className="text-fg-subtle">
                  {formatDublinDateTime(order.createdAt)}
                </span>
                <span className="text-fg">
                  {formatPrice(order.totalCents, order.currency ?? 'EUR')}
                </span>
                <span className="text-fg">
                  {order.status ? copy.orders.status[order.status] : ''}
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}
