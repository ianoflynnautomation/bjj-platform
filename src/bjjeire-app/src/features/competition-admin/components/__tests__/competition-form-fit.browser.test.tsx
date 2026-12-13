import { render } from 'vitest-browser-react'
import { page } from 'vitest/browser'
import { afterEach, describe, expect, it } from 'vitest'
import { CompetitionForm } from '../competition-form'
import { emptyCompetitionForm } from '@/features/competition-admin/utils/competition-form'
import { createDivision } from '@/testing/factories/competition.factory'
import { makeFeatureFlagWrapper } from '@/testing/render-utils'

const wrapper = makeFeatureFlagWrapper({ Competitions: true })

const noop = (): void => {}

// #9195: an admin page reads at phone width down to 320px with nothing to scroll sideways.
// Only a real layout shows it: the divisions table is wider than a phone and must scroll
// inside its own box, not push the page.
describe('CompetitionForm at phone width (browser)', () => {
  afterEach(async () => {
    await page.viewport(1280, 800)
  })

  it.each([320, 360, 390])(
    'given an editable competition with divisions, when the page is %ipx wide, then the page does not scroll sideways',
    async width => {
      await page.viewport(width, 800)

      await render(
        <CompetitionForm
          initialValues={emptyCompetitionForm()}
          initialDivisions={[
            createDivision({ weightClass: '-76 kg' }),
            createDivision({ belt: 'PURPLE', weightClass: '+100.5 kg' }),
          ]}
          submitLabel="Save"
          savingLabel="Saving"
          isSaving={false}
          onSubmit={noop}
        />,
        { wrapper }
      )

      expect(document.documentElement.scrollWidth).toBeLessThanOrEqual(width)
    }
  )
})
