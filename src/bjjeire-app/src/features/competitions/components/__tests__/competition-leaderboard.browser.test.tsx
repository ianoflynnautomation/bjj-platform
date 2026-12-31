import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactNode } from 'react'
import { render } from 'vitest-browser-react'
import { page } from 'vitest/browser'
import { afterEach, describe, expect, it } from 'vitest'
import { createCompetition } from '@/testing/factories/competition.factory'
import { createEmptyLeaderboard } from '@/testing/factories/result.factory'
import { competitionLeaderboardKey } from '../../hooks/useCompetitionLeaderboard'
import { CompetitionLeaderboard } from '../competition-leaderboard'

const competition = createCompetition({ status: 'FINISHED' })
const standing = {
  rank: 1,
  name: 'Straight Blast Gym Naas and Newbridge',
  points: 120,
  gold: 10,
  silver: 4,
  bronze: 2,
}
const leaderboard = createEmptyLeaderboard({
  podiums: [
    {
      divisionId: competition.divisions[0].id ?? '',
      gold: { displayName: 'Aoife Byrne' },
      bronzes: [],
      pointsAwarded: true,
    },
  ],
  academyRanking: [standing],
  affiliationRanking: [standing],
})

function wrapper({ children }: { children: ReactNode }): ReactNode {
  const client = new QueryClient({
    defaultOptions: { queries: { staleTime: Infinity } },
  })
  client.setQueryData(competitionLeaderboardKey(competition.id), leaderboard)
  return <QueryClientProvider client={client}>{children}</QueryClientProvider>
}

// #9199: the ranking tables scroll inside themselves on a phone.
describe('Competition leaderboard (browser)', () => {
  afterEach(async () => {
    await page.viewport(1280, 800)
  })

  it('given a phone, when a finished competition is ranked, then the page does not scroll sideways', async () => {
    await page.viewport(320, 844)
    const screen = await render(
      <CompetitionLeaderboard competition={competition} />,
      { wrapper }
    )

    await expect.element(screen.getByRole('table').first()).toBeVisible()
    expect(document.documentElement.scrollWidth).toBeLessThanOrEqual(320)
  })
})
