import type { JSX } from 'react'
import { Link } from 'react-router'
import PageLayout from '@/components/layout/page-layout'
import { paths } from '@/config/paths'
import { uiContent } from '@/config/ui-content'
import { DirectoryClosedTestIds } from '@/constants/directoryClosedDataTestIds'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'
import { buttonVariants } from '@/lib/button-variants'

const { directoryClosed } = uiContent

/**
 * Where old links to the retired Irish directory land (spec 006, #9002). It
 * links only to pages that are on (#9010) and asks search engines not to index
 * it (#9005); Caddy sends the same as an X-Robots-Tag header for crawlers that
 * run no script.
 */
export default function DirectoryClosedPage(): JSX.Element {
  useDocumentTitle(directoryClosed.documentTitle)
  const competitionsOn = useFeatureFlag('BjjEireCompetitions')
  const shopOn = useFeatureFlag('Merch')

  return (
    <PageLayout>
      <meta name="robots" content="noindex" />
      <section
        className="mx-auto max-w-2xl py-10 text-center sm:py-12"
        aria-labelledby="directory-closed-heading"
        data-testid={DirectoryClosedTestIds.PAGE}
      >
        <h1
          id="directory-closed-heading"
          className="display-expanded text-3xl font-bold text-fg sm:text-4xl"
          data-testid={DirectoryClosedTestIds.HEADING}
        >
          {directoryClosed.heading}
        </h1>
        <p className="mt-4 text-lg text-fg-subtle">
          {directoryClosed.explanation}
        </p>
        <nav aria-label={directoryClosed.linksLabel} className="mt-8">
          <ul className="flex flex-col items-stretch gap-3 sm:flex-row sm:justify-center">
            {competitionsOn && (
              <li>
                <Link
                  to={paths.competitions.getHref()}
                  className={buttonVariants({ className: 'w-full' })}
                  data-testid={DirectoryClosedTestIds.COMPETITIONS_LINK}
                >
                  {directoryClosed.competitionsLink}
                </Link>
              </li>
            )}
            {shopOn && (
              <li>
                <Link
                  to={paths.shop.getHref()}
                  className={buttonVariants({ className: 'w-full' })}
                  data-testid={DirectoryClosedTestIds.SHOP_LINK}
                >
                  {directoryClosed.shopLink}
                </Link>
              </li>
            )}
            <li>
              <Link
                to={paths.about.getHref()}
                className={buttonVariants({
                  variant: 'outline',
                  className: 'w-full',
                })}
                data-testid={DirectoryClosedTestIds.ABOUT_LINK}
              >
                {directoryClosed.aboutLink}
              </Link>
            </li>
          </ul>
        </nav>
      </section>
    </PageLayout>
  )
}
