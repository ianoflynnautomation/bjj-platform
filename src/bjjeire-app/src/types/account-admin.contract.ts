import type { components } from '@/types/generated/api'
import type {
  AdminAccountDto,
  AdminAccountOrderDto,
  AdminAccountSignUpDto,
} from '@/types/account'

type Schemas = components['schemas']

// Exclude, not a mapped `true | never`: a key the SPA invents must fail the build.
type KeysArePublished<Frontend, Api> =
  Exclude<keyof Frontend, keyof Api> extends never ? true : never

type AccountKeys = KeysArePublished<AdminAccountDto, Schemas['AdminAccountDto']>
type SignUpKeys = KeysArePublished<
  AdminAccountSignUpDto,
  Schemas['AdminAccountSignUpDto']
>
type OrderKeys = KeysArePublished<
  AdminAccountOrderDto,
  Schemas['AdminAccountOrderDto']
>

// The organiser's account tools (#7030). Separate checks: the lint fixer deletes an intersection of `true`.
export const accountAdminContractOk = [
  true satisfies AccountKeys,
  true satisfies SignUpKeys,
  true satisfies OrderKeys,
]
