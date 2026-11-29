import type { JSX } from 'react'
import { Link } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { AccountProfileTestIds } from '@/constants/accountDataTestIds'
import { getOwnHistory } from '../api/account-api'
import { OWN_HISTORY_KEY } from '../api/query-keys'

const { history } = uiContent.account

/** The competitor's medal totals and the competitions they entered (#5039). */
export const MedalHistory = function MedalHistory(): JSX.Element {
  const query = useQuery({ queryKey: OWN_HISTORY_KEY, queryFn: getOwnHistory })
  const totals = [
    {
      label: history.gold,
      value: query.data?.gold,
      id: AccountProfileTestIds.HISTORY_GOLD,
    },
    {
      label: history.silver,
      value: query.data?.silver,
      id: AccountProfileTestIds.HISTORY_SILVER,
    },
    {
      label: history.bronze,
      value: query.data?.bronze,
      id: AccountProfileTestIds.HISTORY_BRONZE,
    },
  ]
  const bjjEireCompetitions = query.data?.competitions ?? []

  return (
    <section
      aria-labelledby="competitor-history-heading"
      className="space-y-4"
      data-testid={AccountProfileTestIds.HISTORY}
    >
      <h2 id="competitor-history-heading" className="text-lg font-bold text-fg">
        {history.heading}
      </h2>
      {query.isError && (
        <p role="alert" className="text-sm text-fg-subtle">
          {history.loadFailed}
        </p>
      )}
      {query.isSuccess && (
        <>
          <dl className="grid grid-cols-3 gap-3">
            {totals.map(total => (
              <div
                key={total.label}
                className="rounded-lg bg-surface-solid p-3 text-center shadow-card ring-1 ring-hairline"
              >
                <dt className="text-sm text-fg-subtle">{total.label}</dt>
                <dd
                  className="text-2xl font-bold text-fg"
                  data-testid={total.id}
                >
                  {total.value}
                </dd>
              </div>
            ))}
          </dl>
          {bjjEireCompetitions.length === 0 ? (
            <p
              className="text-sm text-fg-subtle"
              data-testid={AccountProfileTestIds.HISTORY_EMPTY}
            >
              {history.empty}
            </p>
          ) : (
            <table className="w-full text-left text-sm">
              <caption className="sr-only">
                {history.competitionsHeading}
              </caption>
              <thead className="text-fg-subtle">
                <tr>
                  <th scope="col" className="py-2">
                    {history.competitionsHeading}
                  </th>
                  <th scope="col" className="py-2 text-right">
                    {history.gold}
                  </th>
                  <th scope="col" className="py-2 text-right">
                    {history.silver}
                  </th>
                  <th scope="col" className="py-2 text-right">
                    {history.bronze}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline text-fg">
                {bjjEireCompetitions.map(entry => (
                  <tr
                    key={entry.competitionId}
                    data-testid={AccountProfileTestIds.HISTORY_ROW}
                  >
                    <td className="py-2">
                      <Link
                        to={paths.bjjEireCompetition.getHref(entry.slug)}
                        className="font-semibold text-primary-700 hover:underline dark:text-primary-300"
                      >
                        {entry.name}
                      </Link>
                    </td>
                    <td className="py-2 text-right">{entry.gold}</td>
                    <td className="py-2 text-right">{entry.silver}</td>
                    <td className="py-2 text-right">{entry.bronze}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}
    </section>
  )
}
