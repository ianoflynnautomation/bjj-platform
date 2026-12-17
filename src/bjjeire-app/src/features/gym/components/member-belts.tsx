import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useMemberBelts } from '../hooks/useBelts'
import { formatDay, stepLabel } from '../utils/belt-format'

const copy = uiContent.gym.memberBelts

interface MemberBeltsProps {
  memberId: string
}

/** A member's ranks and promotion history on their profile (#9232, #9234). */
export const MemberBelts = function MemberBelts({
  memberId,
}: MemberBeltsProps): JSX.Element {
  const belts = useMemberBelts(memberId)
  const ranks = belts.data?.ranks ?? []
  const promotions = belts.data?.promotions ?? []

  return (
    <section className="space-y-4" data-testid={GymTestIds.MEMBER_BELTS}>
      <h2 className="text-lg font-semibold text-fg">{copy.heading}</h2>
      {belts.isPending && <LoadingState message={copy.heading} />}
      {belts.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void belts.refetch()}
        />
      )}
      {belts.isSuccess && ranks.length === 0 && (
        <p className="text-sm text-fg-muted">{copy.empty}</p>
      )}
      {ranks.length > 0 && (
        <ul aria-label={copy.heading} className="space-y-1">
          {ranks.map(rank => (
            <li key={rank.beltSystemId} className="text-sm text-fg">
              {`${rank.beltSystemName}: ${stepLabel(rank)}`}
            </li>
          ))}
        </ul>
      )}
      {promotions.length > 0 && (
        <>
          <h3 className="text-base font-semibold text-fg">
            {copy.historyHeading}
          </h3>
          <ul aria-label={copy.historyLabel} className="space-y-1">
            {promotions.map(promotion => (
              <li
                key={promotion.id}
                data-testid={GymTestIds.PROMOTION_ROW}
                className="text-sm text-fg"
              >
                {`${formatDay(promotion.on)}: ${stepLabel({
                  rankName: promotion.toRankName,
                  stripes: promotion.toStripes,
                })}, `}
                <span className="text-fg-muted">
                  {promotion.source === 'import' ||
                  typeof promotion.byName !== 'string'
                    ? copy.imported
                    : copy.recordedBy(promotion.byName)}
                </span>
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  )
}
