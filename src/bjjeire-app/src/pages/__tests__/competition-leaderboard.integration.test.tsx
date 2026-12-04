import { screen, within } from '@testing-library/react'
import { describe, it, expect } from 'vitest'
import { CompetitionLeaderboardTestIds } from '@/constants/competitionDataTestIds'
import { uiContent } from '@/config/ui-content'
import {
  createCompetition,
  createDivision,
} from '@/testing/factories/competition.factory'
import {
  createEmptyLeaderboard,
  createMedallist,
  createPodium,
  createStanding,
} from '@/testing/factories/result.factory'
import {
  renderCompetitionPage,
  seedCompetition,
  seedCompetitionLeaderboard,
} from '@/features/competitions/testing/competitions-test-helpers'
import type { CompetitionDto } from '@/types/competitions'

const copy = uiContent.competition.leaderboard

function competition(overrides: Partial<CompetitionDto> = {}): CompetitionDto {
  return createCompetition({
    slug: 'bjjeire',
    name: 'BjjEire',
    divisions: [
      createDivision({
        id: 'division-a',
        belt: 'WHITE',
        weightClass: '-76 kg',
      }),
      createDivision({ id: 'division-b', belt: 'BLUE', weightClass: '-82 kg' }),
    ],
    ...overrides,
  })
}

describe('Competition leaderboard (API + Query + UI)', () => {
  // #5034
  it('given no results yet, when a visitor opens the competition, then they are told results will appear as divisions finish', async () => {
    const bjjeire = competition()
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(bjjeire.id, createEmptyLeaderboard())

    renderCompetitionPage('bjjeire')

    expect(
      await screen.findByTestId(CompetitionLeaderboardTestIds.EMPTY)
    ).toHaveTextContent(copy.empty)
    expect(
      screen.queryByTestId(CompetitionLeaderboardTestIds.PODIUM)
    ).not.toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionLeaderboardTestIds.WINNERS)
    ).not.toBeInTheDocument()
  })

  // #5028
  it('given a recorded podium, when a visitor opens the competition, then they see gold, silver and bronze for that division', async () => {
    const bjjeire = competition()
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [
          createPodium({
            divisionId: 'division-b',
            gold: createMedallist({ displayName: 'Aoife Byrne' }),
            silver: createMedallist({ displayName: 'Ciaran Byrne' }),
            bronzes: [
              createMedallist({ displayName: 'Niamh Byrne' }),
              createMedallist({ displayName: 'Sean Byrne', academy: null }),
            ],
          }),
        ],
      })
    )

    renderCompetitionPage('bjjeire')

    const podium = await screen.findByTestId(
      CompetitionLeaderboardTestIds.PODIUM
    )
    expect(podium).toHaveTextContent('Blue')
    expect(podium).toHaveTextContent('-82 kg')
    const gold = within(podium).getByTestId(CompetitionLeaderboardTestIds.GOLD)
    expect(gold).toHaveTextContent('Aoife Byrne')
    expect(gold).toHaveTextContent(copy.medals.GOLD)
    expect(
      within(podium).getByTestId(CompetitionLeaderboardTestIds.SILVER)
    ).toHaveTextContent('Ciaran Byrne')
    const bronzes = within(podium).getAllByTestId(
      CompetitionLeaderboardTestIds.BRONZE
    )
    expect(bronzes).toHaveLength(2)
    expect(bronzes[1]).toHaveTextContent('Sean Byrne')
    expect(bronzes[1]).toHaveTextContent(copy.noAcademy)
    expect(
      screen.queryByTestId(CompetitionLeaderboardTestIds.EMPTY)
    ).not.toBeInTheDocument()
  })

  // #5032
  it('given a division with one confirmed competitor, when its podium is shown, then it says no team points were awarded', async () => {
    const bjjeire = competition()
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [
          createPodium({
            divisionId: 'division-a',
            silver: null,
            bronzes: [],
            pointsAwarded: false,
          }),
        ],
      })
    )

    renderCompetitionPage('bjjeire')

    expect(
      await screen.findByTestId(CompetitionLeaderboardTestIds.NO_POINTS)
    ).toHaveTextContent(copy.noPoints)
  })

  // #5029, #5030, #5040
  it('given recorded podiums, when a visitor opens the competition, then they see an academy ranking and an affiliation ranking with points and medals', async () => {
    const bjjeire = competition()
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [createPodium({ divisionId: 'division-a' })],
        academyRanking: [
          createStanding({ rank: 1, name: 'Team X', points: 9, gold: 1 }),
          createStanding({
            rank: 2,
            name: 'Team Y',
            points: 9,
            gold: 0,
            silver: 3,
          }),
        ],
        affiliationRanking: [
          createStanding({
            rank: 1,
            name: 'Alliance',
            points: 18,
            gold: 1,
            silver: 3,
          }),
        ],
      })
    )

    renderCompetitionPage('bjjeire')

    const academies = await screen.findByTestId(
      CompetitionLeaderboardTestIds.ACADEMY_RANKING
    )
    const academyRows = within(academies).getAllByTestId(
      CompetitionLeaderboardTestIds.RANKING_ROW
    )
    expect(academyRows).toHaveLength(2)
    expect(academyRows[0]).toHaveTextContent('Team X')
    expect(academyRows[0]).toHaveTextContent('9')
    expect(academyRows[1]).toHaveTextContent('Team Y')
    expect(
      within(academies).getByRole('columnheader', { name: copy.columns.points })
    ).toBeInTheDocument()
    const affiliations = screen.getByTestId(
      CompetitionLeaderboardTestIds.AFFILIATION_RANKING
    )
    expect(
      within(affiliations).getByTestId(
        CompetitionLeaderboardTestIds.RANKING_ROW
      )
    ).toHaveTextContent('Alliance')
    expect(
      within(affiliations).getByTestId(
        CompetitionLeaderboardTestIds.RANKING_ROW
      )
    ).toHaveTextContent('18')
  })

  // #5041
  it('given a finished competition, when a visitor opens it, then the winning academy and affiliation are shown', async () => {
    const bjjeire = competition({
      status: 'FINISHED',
      registrationState: 'CLOSED',
    })
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [createPodium({ divisionId: 'division-a' })],
        academyRanking: [createStanding({ name: 'Team X' })],
        affiliationRanking: [createStanding({ name: 'Alliance' })],
        winners: { academies: ['Team X'], affiliations: ['Alliance'] },
      })
    )

    renderCompetitionPage('bjjeire')

    const winners = await screen.findByTestId(
      CompetitionLeaderboardTestIds.WINNERS
    )
    expect(winners).toHaveTextContent(copy.winners.academy)
    expect(winners).toHaveTextContent('Team X')
    expect(winners).toHaveTextContent(copy.winners.affiliation)
    expect(winners).toHaveTextContent('Alliance')
  })

  // #5041
  it('given joint winners, when a visitor opens the finished competition, then every joint winner is named', async () => {
    const bjjeire = competition({
      status: 'FINISHED',
      registrationState: 'CLOSED',
    })
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [createPodium({ divisionId: 'division-a' })],
        academyRanking: [
          createStanding({ name: 'Team A' }),
          createStanding({ name: 'Team B' }),
        ],
        winners: { academies: ['Team A', 'Team B'], affiliations: [] },
      })
    )

    renderCompetitionPage('bjjeire')

    const winners = await screen.findByTestId(
      CompetitionLeaderboardTestIds.WINNERS
    )
    expect(winners).toHaveTextContent('Team A')
    expect(winners).toHaveTextContent('Team B')
    expect(winners).toHaveTextContent(copy.winners.joint)
  })

  // #5041
  it('given a published competition, when a visitor opens it, then no winners are shown yet', async () => {
    const bjjeire = competition()
    seedCompetition(bjjeire)
    seedCompetitionLeaderboard(
      bjjeire.id,
      createEmptyLeaderboard({
        podiums: [createPodium({ divisionId: 'division-a' })],
        academyRanking: [createStanding()],
      })
    )

    renderCompetitionPage('bjjeire')

    expect(
      await screen.findByTestId(CompetitionLeaderboardTestIds.PODIUM)
    ).toBeInTheDocument()
    expect(
      screen.queryByTestId(CompetitionLeaderboardTestIds.WINNERS)
    ).not.toBeInTheDocument()
  })
})
