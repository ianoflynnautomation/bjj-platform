import { describe, it, expect } from 'vitest'
import { uiContent } from '@/config/ui-content'
import {
  createDivision,
  createCompetition,
} from '@/testing/factories/competition.factory'
import { BOOTSTRAP_LOCATION_ID } from '@/types/organisation'
import {
  emptyCompetitionForm,
  parseEuroToCents,
  toCommand,
  toFormValues,
  validateCompetitionForm,
  type CompetitionFormValues,
} from '../competition-form'

const { validation } = uiContent.competitionAdmin

const valid = (
  overrides: Partial<CompetitionFormValues> = {}
): CompetitionFormValues => ({
  name: 'BjjEire',
  slug: 'bjjeire',
  description: '',
  date: '2026-06-27',
  venueName: 'National Arena',
  venueAddress: '1 Main Street',
  entryFee: '25',
  locationId: BOOTSTRAP_LOCATION_ID,
  opensAt: '2026-06-01T10:00',
  closesAt: '2026-06-20T21:00',
  competitorLimit: '',
  ...overrides,
})

describe('parseEuroToCents', () => {
  it.each([
    ['25', 2500],
    ['25.5', 2550],
    ['25.50', 2550],
    ['0', 0],
    [' 19.99 ', 1999],
    ['0.07', 7],
  ])('given "%s" euro, then it is %i cents', (text, cents) => {
    expect(parseEuroToCents(text)).toBe(cents)
  })

  it.each(['', '-1', '25.555', 'abc', '1,50', '€25'])(
    'given "%s", then it is not a fee',
    text => {
      expect(parseEuroToCents(text)).toBeNull()
    }
  )
})

describe('validateCompetitionForm', () => {
  it('given complete, sensible values, then there are no errors', () => {
    expect(validateCompetitionForm(valid())).toEqual({})
  })

  it('given an empty form, then every required field is reported', () => {
    expect(validateCompetitionForm(emptyCompetitionForm())).toEqual({
      name: validation.nameRequired,
      slug: validation.slugRequired,
      date: validation.dateRequired,
      venueName: validation.venueNameRequired,
      entryFee: validation.feeInvalid,
      locationId: validation.locationRequired,
      opensAt: validation.opensAtRequired,
      closesAt: validation.closesAtRequired,
    })
  })

  it.each([
    [{ name: 'n'.repeat(121) }, 'name', validation.nameTooLong],
    [{ slug: 'BjjEire' }, 'slug', validation.slugInvalid],
    [{ slug: 'bjj--eire' }, 'slug', validation.slugInvalid],
    [{ slug: 'admin' }, 'slug', validation.slugReserved],
    [
      { description: 'd'.repeat(4001) },
      'description',
      validation.descriptionTooLong,
    ],
    [{ venueName: 'v'.repeat(101) }, 'venueName', validation.venueNameTooLong],
    [
      { venueAddress: 'a'.repeat(201) },
      'venueAddress',
      validation.venueAddressTooLong,
    ],
    [{ entryFee: '-5' }, 'entryFee', validation.feeInvalid],
    [{ closesAt: '2026-06-01T10:00' }, 'closesAt', validation.windowOrder],
    [{ closesAt: '2026-06-28T00:01' }, 'closesAt', validation.windowAfterDay],
    [{ competitorLimit: '0' }, 'competitorLimit', validation.limitInvalid],
    [{ competitorLimit: '1.5' }, 'competitorLimit', validation.limitInvalid],
  ] as const)('given %o, then %s is reported', (overrides, field, message) => {
    expect(validateCompetitionForm(valid(overrides))).toEqual({
      [field]: message,
    })
  })

  it('given registration closes exactly at the end of the competition day, then it is accepted', () => {
    expect(
      validateCompetitionForm(valid({ closesAt: '2026-06-28T00:00' }))
    ).toEqual({})
  })
})

describe('toCommand', () => {
  it('given form values, then money is cents, times are UTC instants and blanks are null', () => {
    const divisions = [createDivision({ id: 'kept' })]

    expect(
      toCommand(valid({ name: '  BjjEire  ', entryFee: '25.50' }), divisions)
    ).toEqual({
      slug: 'bjjeire',
      locationId: BOOTSTRAP_LOCATION_ID,
      name: 'BjjEire',
      description: null,
      date: '2026-06-27',
      venue: { venue: 'National Arena', address: '1 Main Street' },
      entryFeeCents: 2550,
      registrationOpensAt: '2026-06-01T09:00:00.000Z',
      registrationClosesAt: '2026-06-20T20:00:00.000Z',
      competitorLimit: null,
      divisions,
    })
  })

  it('given a limit and an existing venue with coordinates, then both are carried', () => {
    const coordinates = { type: 'Point', coordinates: [-6.26, 53.35] } as const
    const command = toCommand(valid({ competitorLimit: '200' }), [], {
      venue: 'Old name',
      address: 'Old address',
      coordinates: { ...coordinates, coordinates: [-6.26, 53.35] },
    })

    expect(command.competitorLimit).toBe(200)
    expect(command.venue).toEqual({
      venue: 'National Arena',
      address: '1 Main Street',
      coordinates: { type: 'Point', coordinates: [-6.26, 53.35] },
    })
  })
})

describe('a hosting location outside Ireland', () => {
  // #9111: 23:00 in New York on 15 June is 03:00 UTC the next day.
  it('given a New York location, then the window is converted on that clock', () => {
    const command = toCommand(
      valid({
        date: '2026-06-15',
        opensAt: '2026-06-01T08:00',
        closesAt: '2026-06-15T23:00',
      }),
      [],
      undefined,
      'America/New_York'
    )
    expect(command.registrationOpensAt).toBe('2026-06-01T12:00:00.000Z')
    expect(command.registrationClosesAt).toBe('2026-06-16T03:00:00.000Z')
    expect(
      validateCompetitionForm(
        valid({
          date: '2026-06-15',
          opensAt: '2026-06-01T08:00',
          closesAt: '2026-06-15T23:00',
        }),
        'America/New_York'
      )
    ).toEqual({})
  })
})

describe('toFormValues', () => {
  it('given a competition from the API, then the form shows euro and Irish wall-clock times', () => {
    expect(
      toFormValues(
        createCompetition({
          name: 'BjjEire',
          slug: 'bjjeire',
          description: null,
          entryFeeCents: 2550,
          competitorLimit: 200,
        })
      )
    ).toEqual({
      name: 'BjjEire',
      slug: 'bjjeire',
      description: '',
      date: '2026-06-27',
      venueName: 'National Arena',
      venueAddress: '1 Main Street, Dublin',
      entryFee: '25.50',
      locationId: '',
      opensAt: '2026-06-01T10:00',
      closesAt: '2026-06-20T21:00',
      competitorLimit: '200',
    })
  })
})
