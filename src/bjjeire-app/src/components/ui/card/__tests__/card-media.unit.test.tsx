import { render, screen } from '@testing-library/react'
import { TrophyIcon } from '@heroicons/react/24/outline'
import { describe, expect, it } from 'vitest'
import { CardMedia } from '@/components/ui/card/card-media'

// #9198: no organisation's identity is built in; a missing image shows a neutral placeholder.
describe('CardMedia', () => {
  it('given no image, when it renders, then a decorative placeholder in theme colours stands in and no image is requested', () => {
    render(
      <CardMedia
        alt=""
        icon={TrophyIcon}
        imageTestId="image"
        placeholderTestId="placeholder"
      />
    )

    const placeholder = screen.getByTestId('placeholder')
    expect(placeholder).toHaveAttribute('aria-hidden', 'true')
    expect(placeholder.className).toMatch(/\bbg-muted\b/)
    expect(screen.queryByRole('img')).not.toBeInTheDocument()
    expect(screen.queryByTestId('image')).not.toBeInTheDocument()
  })

  it('given an image, when it renders, then the whole image shows, lazily, on the theme surface', () => {
    render(
      <CardMedia
        src="/logo.png"
        alt="Rash guard"
        icon={TrophyIcon}
        imageTestId="image"
        placeholderTestId="placeholder"
      />
    )

    const image = screen.getByRole('img', { name: 'Rash guard' })
    expect(image).toHaveAttribute('src', '/logo.png')
    expect(image).toHaveAttribute('loading', 'lazy')
    expect(image.className).toMatch(/\bobject-contain\b/)
    expect(screen.queryByTestId('placeholder')).not.toBeInTheDocument()
  })
})
