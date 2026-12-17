import type { JSX } from 'react'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { GymTestIds } from '@/constants/gymDataTestIds'
import { useBeltSystems } from '../hooks/useBelts'
import { BeltSystemEditor } from './belt-system-editor'

const copy = uiContent.gym.belts

/** Every belt system the organisation uses, each editable by the owner (#9230). */
export const BeltSystemsPanel = function BeltSystemsPanel(): JSX.Element {
  const systems = useBeltSystems()

  return (
    <section className="space-y-8" data-testid={GymTestIds.BELT_SYSTEMS}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {systems.isPending && <LoadingState message={copy.heading} />}
      {systems.isError && (
        <ErrorState
          message={copy.loadFailed}
          onRetry={() => void systems.refetch()}
        />
      )}
      {(systems.data ?? []).map(system => (
        <BeltSystemEditor key={system.id} system={system} />
      ))}
    </section>
  )
}
