import type { JSX } from 'react'
import { Link } from 'react-router'
import { StarIcon } from '@heroicons/react/20/solid'
import { branding } from '@/config/branding'
import { env } from '@/config/env'
import { FooterTestIds } from '@/constants/commonDataTestIds'
import { uiContent } from '@/config/ui-content'
import { GitHubIcon } from '@/components/ui/icons/github-icon'
import { useGitHubRepo } from '@/hooks/useGitHubRepo'
import { useNavItems } from './navigation/use-nav-items'

interface FooterProps {
  'data-testid'?: string
}

const Footer = function Footer({
  'data-testid': dataTestIdFromProp,
}: FooterProps): JSX.Element {
  const rootTestId = dataTestIdFromProp ?? FooterTestIds.ROOT
  const { stars } = useGitHubRepo(env.GITHUB_URL || undefined)
  const navItems = useNavItems()
  const { contactEmail } = branding()

  return (
    <footer
      className="border-t border-hairline bg-muted"
      data-testid={rootTestId}
    >
      <div className="mx-auto min-w-80 max-w-7xl px-4 py-12 sm:px-6 lg:px-8">
        <div className="grid grid-cols-1 gap-8 md:grid-cols-2">
          {/* Quick links */}
          <div>
            <h3
              className="mb-4 text-sm font-semibold text-fg"
              data-testid={FooterTestIds.QUICK_LINKS_HEADING}
            >
              {uiContent.footer.quickLinksTitle}
            </h3>
            <ul className="space-y-2">
              {navItems.map(item => (
                <li key={item.id}>
                  <Link
                    to={item.to}
                    className="text-sm text-fg-muted underline-offset-2 transition-colors hover:text-fg hover:underline focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                    data-testid={FooterTestIds.QUICK_LINK}
                  >
                    {item.label}
                  </Link>
                </li>
              ))}
            </ul>
          </div>

          {/* GitHub CTA */}
          {env.GITHUB_URL && (
            <div>
              <h3 className="mb-4 text-sm font-semibold text-fg">
                {uiContent.footer.githubTitle}
              </h3>
              <a
                href={env.GITHUB_URL}
                target="_blank"
                rel="noopener noreferrer"
                className="inline-flex items-center gap-2.5 rounded-lg bg-surface-solid px-4 py-2.5 text-sm font-medium text-fg-muted ring-1 ring-hairline transition-colors hover:bg-canvas hover:text-fg focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus"
                data-testid={FooterTestIds.GITHUB_LINK}
                aria-label={uiContent.footer.githubLinkLabel}
              >
                <GitHubIcon className="h-5 w-5 shrink-0" />
                {uiContent.footer.githubLinkLabel}
                {stars !== undefined && (
                  <span
                    className="ml-1 inline-flex min-w-16 items-center gap-1 rounded-full bg-muted px-2 py-0.5 text-xs font-semibold text-fg-muted"
                    data-testid={FooterTestIds.GITHUB_STARS}
                  >
                    <StarIcon className="h-3 w-3" aria-hidden="true" />
                    {stars.toLocaleString()} {uiContent.footer.githubStarsLabel}
                  </span>
                )}
              </a>
            </div>
          )}
        </div>

        {contactEmail && (
          <p className="mt-8 text-sm">
            <a
              href={`mailto:${contactEmail}`}
              className="font-medium text-accent underline-offset-2 hover:underline"
              data-testid={FooterTestIds.CONTACT}
            >
              {uiContent.footer.contactLabel} {contactEmail}
            </a>
          </p>
        )}

        <div className="mt-8 border-t border-hairline pt-6">
          <p
            className="text-sm text-fg-muted"
            data-testid={FooterTestIds.COPYRIGHT}
          >
            © {new Date().getFullYear()} {uiContent.brand.displayName}.{' '}
            {uiContent.footer.copyrightSuffix}
          </p>
        </div>
      </div>
    </footer>
  )
}

export default Footer
