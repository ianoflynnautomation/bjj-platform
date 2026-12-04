import { act } from 'react'
import { screen } from '@testing-library/react'
import { describe, expect, it } from 'vitest'
import { http, HttpResponse } from 'msw'
import { bootstrap } from '@/bootstrap'
import { uiContent } from '@/config/ui-content'
import { ConfigurationErrorTestIds } from '@/constants/commonDataTestIds'
import { server } from '@/testing/msw/server'

describe('configuration error', () => {
  // #9142: one smoke of the error page. The matrix lives in the runtime-config unit test.
  it('given /config.json is missing a required value, when the site starts, then only the error page is shown', async () => {
    server.use(
      http.get('*/config.json', () => HttpResponse.json({ apiUrl: '/api' }))
    )
    const container = document.createElement('div')
    document.body.appendChild(container)

    await act(async () => {
      await bootstrap(container)
    })

    expect(
      await screen.findByTestId(ConfigurationErrorTestIds.HEADING)
    ).toHaveTextContent(uiContent.configurationError.title)
    expect(screen.queryByRole('navigation')).not.toBeInTheDocument()
    expect(
      screen.queryByRole('heading', {
        name: uiContent.competitions.pageTitle.all,
      })
    ).not.toBeInTheDocument()
  })
})
