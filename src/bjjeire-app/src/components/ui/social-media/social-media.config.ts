import { SiInstagram, SiFacebook, SiX, SiYoutube } from 'react-icons/si'

// ds-allow-hardcode:start: each platform's own brand colour, shown only on hover over its logo.
export const platformConfig = {
  instagram: {
    IconComponent: SiInstagram,
    hoverTextColorClass: 'hover:text-[#E1306C]',
    label: 'Instagram',
  },
  facebook: {
    IconComponent: SiFacebook,
    hoverTextColorClass: 'hover:text-[#1877F2]',
    label: 'Facebook',
  },
  x: {
    IconComponent: SiX,
    hoverTextColorClass: 'hover:text-white',
    label: 'X',
  },
  youTube: {
    IconComponent: SiYoutube,
    hoverTextColorClass: 'hover:text-[#FF0000]',
    label: 'YouTube',
  },
} as const
// ds-allow-hardcode:end

export type KnownPlatform = keyof typeof platformConfig

export function isKnownPlatform(platform: string): platform is KnownPlatform {
  return platform in platformConfig
}
