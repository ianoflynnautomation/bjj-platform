export const shop = {
  documentTitle: 'Shop | BJJ Éire',
  pageTitle: {
    all: 'Shop',
    foundPrefix: 'Found',
    foundSuffixSingular: 'store.',
    foundSuffixPlural: 'stores.',
  },
  hero: {
    tagline: 'Shop',
    subtitle:
      'Irish BJJ stores: links to official websites for Brazilian Jiu-Jitsu stores active in Ireland and internationally.',
    imageAlt: 'BJJ Éire Shop banner',
  },
  search: {
    label: 'Search stores',
    placeholder: 'Search by name',
    clearLabel: 'Clear search',
    resultsSrPrefix: 'Showing',
    resultsSrSuffix: 'stores',
    resultsSrSuffixSingular: 'store',
    noResultsTitle: 'No Results Found',
    noResultsMessage: 'No stores matched your search. Try different keywords.',
    noResultsHint: 'Check the spelling or try fewer words.',
  },
  list: {
    ariaLabel: 'Brazilian Jiu-Jitsu stores',
  },
  errors: {
    loadFailed: 'Failed to load stores. Please try again.',
    /** Shop with only merch on (#6028): there is no directory to blame. */
    pageFailed: 'Shop could not be loaded. Please try again.',
  },
  noData: {
    title: 'No Stores Found',
    messageLine1: 'No stores are available right now.',
    messageLine2: 'Check back later.',
  },
  card: {
    fallbackName: 'Unnamed store',
    logoAlt: 'Logo for',
    visitWebsiteButton: 'Visit Website',
    noWebsiteButton: 'Website Unavailable',
  },
} as const
