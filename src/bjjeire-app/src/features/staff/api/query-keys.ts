// `admin-` first, so signing out forgets them with every other admin read.
export const STAFF_LOGINS_KEY = ['admin-staff', 'logins'] as const
export const SUPPORT_GRANTS_KEY = ['admin-staff', 'support-grants'] as const
export const supportActionsKey = (grantId: string) =>
  ['admin-staff', 'support-grants', grantId, 'actions'] as const
