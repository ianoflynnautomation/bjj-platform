import type { JSX } from 'react'
import { uiContent } from '@/config/ui-content'
import { AdminFrame } from '@/features/admin/components/admin-frame'
import { BookingAdminPanel } from '@/features/booking/components/booking-admin-panel'
import { useFeatureFlag } from '@/features/feature-flags'
import { useDocumentTitle } from '@/hooks/useDocumentTitle'

const copy = uiContent.booking.admin

/** Class lists, cancellation rules and private-lesson times, while Booking is on (spec 010 slice S7). */
export default function AdminBookingsPage(): JSX.Element {
  useDocumentTitle(copy.documentTitle)
  const booking = useFeatureFlag('Booking')
  return (
    <AdminFrame signInMessage={copy.signInMessage} area="bookings">
      {booking ? <BookingAdminPanel /> : null}
    </AdminFrame>
  )
}
