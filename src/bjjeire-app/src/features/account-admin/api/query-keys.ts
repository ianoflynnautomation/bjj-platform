/** One account the organiser looked up by its exact email (#7030). */
export const accountLookupKey = (email: string) =>
  ['admin-account', email] as const
