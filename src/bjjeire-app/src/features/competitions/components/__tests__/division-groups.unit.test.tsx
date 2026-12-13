import { render, screen, within } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { uiContent } from '@/config/ui-content'
import { CompetitionPageTestIds } from '@/constants/competitionDataTestIds'
import { createDivision } from '@/testing/factories/competition.factory'
import { DivisionGroups } from '../division-groups'

const { details } = uiContent.competition

// #9199: an age every division in a group shares is said once, not on every row.
describe('DivisionGroups', () => {
  it('given a group whose divisions share one age, when it renders, then the age is named once beside the heading and there is no age column', () => {
    render(
      <DivisionGroups
        divisions={[
          createDivision({ belt: 'WHITE' }),
          createDivision({ belt: 'BLUE' }),
        ]}
      />
    )

    const group = screen.getByTestId(CompetitionPageTestIds.DIVISION_GROUP)
    expect(
      within(group).getByRole('heading', { name: 'Gi · Male' })
    ).toBeInTheDocument()
    expect(within(group).getAllByText('Adult')).toHaveLength(1)
    expect(
      within(group).queryByRole('columnheader', { name: details.ageColumn })
    ).not.toBeInTheDocument()
  })

  it('given a group with mixed ages, when it renders, then each row names its age', () => {
    render(
      <DivisionGroups
        divisions={[
          createDivision({ ageCategory: 'ADULT' }),
          createDivision({ ageCategory: 'MASTER_1' }),
        ]}
      />
    )

    const group = screen.getByTestId(CompetitionPageTestIds.DIVISION_GROUP)
    expect(
      within(group).getByRole('columnheader', { name: details.ageColumn })
    ).toBeInTheDocument()
    const rows = within(group).getAllByTestId(
      CompetitionPageTestIds.DIVISION_ROW
    )
    expect(rows[0]).toHaveTextContent('Adult')
    expect(rows[1]).toHaveTextContent('Master 1')
  })
})
