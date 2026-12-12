import type { JSX } from 'react'
import { Link } from 'react-router'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AdminTestIds } from '@/constants/adminDataTestIds'

const copy = uiContent.staff.notAllowed

/** What a staff member sees at the address of a part their role does not cover (#9103). */
export const NotAllowed = function NotAllowed(): JSX.Element {
  return (
    <section
      aria-labelledby="admin-not-allowed-heading"
      className="mx-auto max-w-lg space-y-3 rounded-xl bg-surface-solid p-6 text-center ring-1 ring-hairline"
      data-testid={AdminTestIds.NOT_ALLOWED}
    >
      <h1 id="admin-not-allowed-heading" className="text-lg font-bold text-fg">
        {copy.heading}
      </h1>
      <p className="text-sm text-fg-subtle">{copy.message}</p>
      <Link
        to={paths.admin.getHref()}
        className="inline-block font-semibold text-primary-700 underline-offset-2 hover:underline dark:text-primary-300"
      >
        {copy.back}
      </Link>
    </section>
  )
}
