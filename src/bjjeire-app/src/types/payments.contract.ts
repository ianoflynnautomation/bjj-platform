import type { components } from '@/types/generated/api'
import type {
  OnboardingLinkDto,
  PayeeDto,
  PaymentSettingsDto,
  SwitchPaymentModeCommand,
} from '@/types/organisation'

type Schemas = components['schemas']

// Exclude, not a mapped `true | never`: a key the SPA invents must fail the build.
type KeysArePublished<Frontend, Api> =
  Exclude<keyof Frontend, keyof Api> extends never ? true : never

type SettingsKeys = KeysArePublished<
  PaymentSettingsDto,
  Schemas['PaymentSettingsDto']
>
type PayeeKeys = KeysArePublished<PayeeDto, Schemas['PayeeDto']>
type LinkKeys = KeysArePublished<
  OnboardingLinkDto,
  Schemas['OnboardingLinkDto']
>
type SwitchKeys = KeysArePublished<
  SwitchPaymentModeCommand,
  Schemas['SwitchPaymentModeCommand']
>

// Separate checks. An intersection of `true` is redundant, and the lint fixer deletes it.
export const paymentsContractOk = [
  true satisfies SettingsKeys,
  true satisfies PayeeKeys,
  true satisfies LinkKeys,
  true satisfies SwitchKeys,
] as const
