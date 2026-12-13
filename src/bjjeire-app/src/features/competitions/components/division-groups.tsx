import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { cn } from '@/lib/cn'
import { CompetitionPageTestIds } from '@/constants/competitionDataTestIds'
import type { DivisionDto } from '@/types/competitions'
import { groupDivisions } from '../utils/competition-format'

const { details, ageCategories, belts } = uiContent.competition

interface DivisionGroupsProps {
  divisions: readonly DivisionDto[]
}

export const DivisionGroups = function DivisionGroups({
  divisions,
}: DivisionGroupsProps): JSX.Element {
  const groups = groupDivisions(divisions)

  if (groups.length === 0) {
    return <p className="text-sm text-fg-subtle">{details.noDivisions}</p>
  }

  return (
    <div
      className={cn('grid gap-6', groups.length > 1 && 'md:grid-cols-2')}
      data-testid={CompetitionPageTestIds.DIVISIONS}
    >
      {groups.map(group => {
        // #9199: an age every division shares is named once, beside the heading.
        const ages = new Set(group.divisions.map(d => d.ageCategory))
        const sharedAge = ages.size === 1 ? [...ages][0] : null
        return (
          <section
            key={group.key}
            aria-labelledby={`division-group-${group.key}`}
            className="overflow-hidden rounded-xl bg-surface-solid ring-1 ring-hairline"
            data-testid={CompetitionPageTestIds.DIVISION_GROUP}
          >
            <div className="flex items-baseline justify-between gap-3 border-b border-hairline bg-muted px-4 py-2">
              <h3
                id={`division-group-${group.key}`}
                className="text-sm font-bold text-fg"
              >
                {group.label}
              </h3>
              {sharedAge && (
                <p className="text-xs font-semibold text-fg-muted">
                  {ageCategories[sharedAge]}
                </p>
              )}
            </div>
            <table className="w-full text-left text-sm">
              <thead className="text-xs uppercase tracking-wider text-fg-subtle">
                <tr>
                  {!sharedAge && (
                    <th scope="col" className="px-4 py-2 font-semibold">
                      {details.ageColumn}
                    </th>
                  )}
                  <th scope="col" className="px-4 py-2 font-semibold">
                    {details.beltColumn}
                  </th>
                  <th
                    scope="col"
                    className="px-4 py-2 text-right font-semibold"
                  >
                    {details.weightColumn}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline text-fg-muted">
                {group.divisions.map((division, index) => (
                  <tr
                    key={division.id ?? `${group.key}-${index}`}
                    data-testid={CompetitionPageTestIds.DIVISION_ROW}
                  >
                    {!sharedAge && (
                      <td className="px-4 py-2">
                        {ageCategories[division.ageCategory]}
                      </td>
                    )}
                    <td className="px-4 py-2">{belts[division.belt]}</td>
                    <td className="px-4 py-2 text-right tabular-nums">
                      {division.weightClass}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </section>
        )
      })}
    </div>
  )
}
