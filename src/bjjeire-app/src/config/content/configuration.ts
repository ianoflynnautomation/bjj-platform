/** Shown instead of the site when /config.json is present but not valid (#9142). */
export const configurationError = {
  title: 'This site cannot start',
  body: 'The site settings are missing or not valid. Nothing else is shown until they are fixed.',
} as const

/** Shown when competitions and the shop are both off, or the switch list did not load (#9163). */
export const unavailable = {
  documentTitle: 'This site is unavailable',
  title: 'This site is unavailable',
  body: 'There is nothing to show here at the moment.',
} as const
