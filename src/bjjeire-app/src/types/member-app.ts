/** The members' phone app (spec 010 slice S8). */

export interface NotificationKinds {
  booking: boolean
  waitlist: boolean
  payment: boolean
  promotion: boolean
}

export interface PushSubscriptionDto {
  id: string
  endpoint: string
  kinds: NotificationKinds
}

export interface SubscribeCommand {
  endpoint: string
  keys: { p256dh: string; auth: string }
}

export interface OrganisationChoice {
  id: string
  name: string
  url: string
  logoUrl: string
  current: boolean
}

export interface AthleteOrganisations {
  athleteId: string
  organisations: OrganisationChoice[]
}

/** `GET /api/v1/me/check-in`. The code changes about every 30 seconds. */
export interface CheckInCode {
  code: string
  expiresAt: string
}
