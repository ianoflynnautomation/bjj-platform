import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { createCompetitionSummary } from '@/testing/factories/competition.factory'
import { renderWithProviders } from '@/testing/render-utils'
import { CompetitionCard } from '../competition-card'

// #9199: the page's own main action leads; a card's link is quiet and the whole card opens it.
describe('CompetitionCard', () => {
  it('given a card, when it renders, then its link is an outline button stretched over the whole card', () => {
    const competition = createCompetitionSummary()
    renderWithProviders(<CompetitionCard competition={competition} />)

    const link = screen.getByRole('link')
    expect(link.className).not.toMatch(/\bbg-accent\b/)
    expect(link.className).toMatch(/\bborder-border-strong\b/)
    expect(link.className).toMatch(/after:absolute/)
    expect(link.className).toMatch(/after:inset-0/)
  })
})
