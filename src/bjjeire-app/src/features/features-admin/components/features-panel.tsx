import { useState, type JSX } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { FeaturesTestIds } from '@/constants/featuresDataTestIds'
import type {
  FeatureScope,
  FeatureSettingView,
  PresetResult,
} from '@/types/features'
import { applyPreset, updateFeature } from '../api/feature-admin-api'
import { FEATURE_SETTINGS_KEY } from '../api/query-keys'
import { useFeatureSettings } from '../hooks/use-feature-settings'
import {
  interpretSwitchError,
  type SwitchRequest,
} from '../utils/feature-problem'
import {
  isInsightsFeature,
  storedSwitch,
  switchVersion,
} from '../utils/feature-target'
import { ChangeList } from './change-list'
import { FeatureRow } from './feature-row'
import { ImpactConfirm } from './impact-confirm'
import { NeedsOffer } from './needs-offer'
import { PresetActions } from './preset-actions'

const copy = uiContent.featuresAdmin

type Pending =
  | { kind: 'preset'; preset: 'essentials' | 'complete'; result: PresetResult }
  | { kind: 'needs'; request: SwitchRequest; missing: string[] }
  | { kind: 'impact'; request: SwitchRequest; impact: string[] }

/** The owner's list of Gym and Insights switches (#9200 to #9204). */
export const FeaturesPanel = function FeaturesPanel(): JSX.Element {
  const settings = useFeatureSettings()
  const queryClient = useQueryClient()
  const [pending, setPending] = useState<Pending | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const rows = settings.data ?? []
  const gymRows = rows.filter(row => !isInsightsFeature(row.feature))
  const insightRows = rows.filter(row => isInsightsFeature(row.feature))

  async function refresh(): Promise<void> {
    await queryClient.invalidateQueries({ queryKey: FEATURE_SETTINGS_KEY })
  }

  async function runSwitch(
    request: SwitchRequest,
    confirmImpact = false
  ): Promise<void> {
    setBusy(true)
    setError(null)
    try {
      await updateFeature(request.feature, {
        scope: request.scope,
        locationIds: request.locationIds,
        version: request.version,
        confirmImpact: confirmImpact ? true : undefined,
      })
      setPending(null)
      await refresh()
    } catch (failure: unknown) {
      const followUp = interpretSwitchError(failure, request, copy.saveFailed)
      if (followUp.kind === 'message') {
        setError(followUp.message)
      } else {
        setPending(followUp)
      }
    } finally {
      setBusy(false)
    }
  }

  function onSwitch(
    row: FeatureSettingView,
    scope: FeatureScope,
    locationIds: string[]
  ): void {
    void runSwitch({
      feature: storedSwitch(row),
      scope,
      locationIds,
      version: row.version,
    })
  }

  async function preview(preset: 'essentials' | 'complete'): Promise<void> {
    setBusy(true)
    setError(null)
    setPending(null)
    try {
      const result = await applyPreset({ preset, dryRun: true })
      setPending({ kind: 'preset', preset, result })
    } catch (failure: unknown) {
      const followUp = interpretSwitchError(
        failure,
        { feature: preset, scope: 'off', locationIds: [], version: 0 },
        copy.saveFailed
      )
      setError(followUp.kind === 'message' ? followUp.message : copy.saveFailed)
    } finally {
      setBusy(false)
    }
  }

  async function confirmPreset(): Promise<void> {
    if (pending?.kind !== 'preset') {
      return
    }
    if (pending.result.changes.length === 0) {
      setPending(null)
      return
    }
    setBusy(true)
    setError(null)
    try {
      await applyPreset({
        preset: pending.preset,
        dryRun: false,
        confirmImpact: true,
      })
      setPending(null)
      await refresh()
    } catch (failure: unknown) {
      const followUp = interpretSwitchError(
        failure,
        { feature: pending.preset, scope: 'off', locationIds: [], version: 0 },
        copy.saveFailed
      )
      setError(followUp.kind === 'message' ? followUp.message : copy.saveFailed)
    } finally {
      setBusy(false)
    }
  }

  async function confirmNeeds(): Promise<void> {
    if (pending?.kind !== 'needs') {
      return
    }
    setBusy(true)
    setError(null)
    try {
      const latest = settings.data ?? []
      for (const name of pending.missing) {
        const target = switchVersion(latest, name)
        await updateFeature(target.feature, {
          scope: 'allLocations',
          locationIds: [],
          version: target.version,
        })
      }
      await updateFeature(pending.request.feature, {
        scope: pending.request.scope,
        locationIds: pending.request.locationIds,
        version: pending.request.version,
      })
      setPending(null)
      await refresh()
    } catch (failure: unknown) {
      const followUp = interpretSwitchError(
        failure,
        pending.request,
        copy.saveFailed
      )
      setError(followUp.kind === 'message' ? followUp.message : copy.saveFailed)
    } finally {
      setBusy(false)
    }
  }

  if (settings.isPending) {
    return <LoadingState message={copy.heading} />
  }
  if (settings.isError) {
    return (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void settings.refetch()}
      />
    )
  }

  return (
    <section className="space-y-8" data-testid={FeaturesTestIds.ROOT}>
      <header className="space-y-2">
        <h1 className="text-2xl font-bold text-fg">{copy.heading}</h1>
        <p className="text-sm text-fg-subtle">{copy.intro}</p>
      </header>
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
        >
          {error}
        </p>
      )}
      <PresetActions
        disabled={busy}
        onEssentials={() => void preview('essentials')}
        onComplete={() => void preview('complete')}
      />
      {pending?.kind === 'preset' && (
        <ChangeList
          result={pending.result}
          disabled={busy}
          onConfirm={() => void confirmPreset()}
          onCancel={() => setPending(null)}
        />
      )}
      {pending?.kind === 'needs' && (
        <NeedsOffer
          missing={pending.missing}
          disabled={busy}
          onConfirm={() => void confirmNeeds()}
          onCancel={() => setPending(null)}
        />
      )}
      {pending?.kind === 'impact' && (
        <ImpactConfirm
          impact={pending.impact}
          disabled={busy}
          onConfirm={() => void runSwitch(pending.request, true)}
          onCancel={() => setPending(null)}
        />
      )}
      <div className="space-y-8" data-testid={FeaturesTestIds.LIST}>
        <FeatureGroup
          title={copy.groups.gym}
          rows={gymRows}
          busy={busy}
          onSwitch={onSwitch}
        />
        <FeatureGroup
          title={copy.groups.insights}
          rows={insightRows}
          busy={busy}
          onSwitch={onSwitch}
        />
      </div>
    </section>
  )
}

interface FeatureGroupProps {
  title: string
  rows: FeatureSettingView[]
  busy: boolean
  onSwitch: (
    row: FeatureSettingView,
    scope: FeatureScope,
    locationIds: string[]
  ) => void
}

const FeatureGroup = function FeatureGroup({
  title,
  rows,
  busy,
  onSwitch,
}: FeatureGroupProps): JSX.Element {
  return (
    <section className="space-y-3">
      <h2 className="text-lg font-semibold text-fg">{title}</h2>
      <ul className="space-y-3">
        {rows.map(row => (
          <FeatureRow
            key={row.feature}
            row={row}
            busy={busy}
            onSwitch={onSwitch}
          />
        ))}
      </ul>
    </section>
  )
}
