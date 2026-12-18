import { describe, expect, it } from 'vitest'
import { createPublicPlan } from '@/testing/factories/billing.factory'
import { parseRetryDays } from '../billing-format'
import { joinPrice } from '../join-plan'

const DUBLIN = 'bbbbbbbbbbbbbbbbbbbbbbbb'
const CORK = 'cccccccccccccccccccccccc'

describe('parseRetryDays (T108)', () => {
  it.each([
    ['1, 3, 5, 7', [1, 3, 5, 7]],
    ['2', [2]],
    [' 4 ,10 ', [4, 10]],
  ])('accepts %s', (text, days) => {
    expect(parseRetryDays(text)).toEqual(days)
  })

  it.each([
    '',
    '3, 1',
    '0',
    '31',
    '1.5',
    'a',
    '1,2,3,4,5,6,7,8,9,10,11',
    '2, 2',
  ])('refuses %j', text => {
    expect(parseRetryDays(text)).toBeNull()
  })
})

// ds-allow-hardcode:start: an issue number, not a colour
describe('joinPrice (#9211)', () => {
  // ds-allow-hardcode:end
  const plan = createPublicPlan({
    prices: [
      { locationId: DUBLIN, amount: 7900, currency: 'EUR' },
      { locationId: CORK, amount: 6900, currency: 'EUR' },
    ],
  })

  it('uses the location the link names when Billing is on there', () => {
    expect(joinPrice(plan, CORK, () => true)?.locationId).toBe(CORK)
  })

  it('falls back to the first location with Billing on', () => {
    expect(joinPrice(plan, null, id => id === CORK)?.amount).toBe(6900)
    expect(joinPrice(plan, DUBLIN, id => id === CORK)?.locationId).toBe(CORK)
  })

  it('offers nothing when Billing is off wherever the plan is sold', () => {
    expect(joinPrice(plan, DUBLIN, () => false)).toBeNull()
  })
})
