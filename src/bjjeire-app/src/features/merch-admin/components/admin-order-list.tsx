import { useState, type JSX } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useSearchParams } from 'react-router'
import { Badge } from '@/components/ui/badge/badge'
import { Button } from '@/components/ui/button/button'
import { SelectField } from '@/components/ui/form/select-field'
import Pagination from '@/components/ui/grid/pagination'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { MerchAdminOrderTestIds } from '@/constants/merchDataTestIds'
import { downloadCsv } from '@/features/competition-admin/utils/download-csv'
import { formatPrice } from '@/features/merch/utils/merch-format'
import { usePaginatedQuery } from '@/hooks/usePaginatedQuery'
import { formatDate } from '@/utils/date-utils'
import {
  ORDER_STATUSES,
  UNSETTLED_REFUND_STATUSES,
  type AdminOrderDto,
  type OrderStatus,
} from '@/types/orders'
import type { PaginatedResponse } from '@/types/common'
import { exportAdminOrders, getAdminOrders } from '../api/merch-admin-api'
import { ADMIN_ORDERS_KEY, ADMIN_PRODUCTS_KEY } from '../api/query-keys'
import { problemMessage } from '../utils/problem-message'
import { OrderRowActions } from './order-row-actions'

const { orders: copy } = uiContent.merchAdmin

const STATUS_COLOURS = {
  AWAITING_PAYMENT: 'amber',
  CONFIRMED: 'success',
  DISPATCHED: 'slate',
  EXPIRED: 'slate',
  REFUNDED: 'red',
} as const satisfies Record<OrderStatus, string>

/** Today in Ireland as YYYY-MM-DD, the date the API names its own export by. */
function irishToday(): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Europe/Dublin',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date())
}

/** A late payment whose automatic refund is on it was paid, even though its hold had ended. */
function statusLabel(order: AdminOrderDto): string {
  return order.status === 'EXPIRED' && order.paymentStatus === 'PAID'
    ? copy.paidLate
    : copy.statuses[order.status]
}

type RefundFilter = 'unsettled' | null

interface OrderListParams {
  page?: number
  status: OrderStatus | null
  refund: RefundFilter
}

function refundStatuses(
  refund: RefundFilter
): typeof UNSETTLED_REFUND_STATUSES {
  return refund === 'unsettled' ? UNSETTLED_REFUND_STATUSES : []
}

const cellClass = 'px-3 py-3 align-top text-sm text-fg'
const headClass =
  'px-3 py-2 text-left text-xs font-semibold uppercase tracking-wider text-fg-subtle'

/** Every order with the organiser's tools: filter, export, dispatch and refund (#6018 to #6021). */
export const AdminOrderList = function AdminOrderList(): JSX.Element {
  const queryClient = useQueryClient()
  const [notice, setNotice] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  // The overview's counts link here with the filter in the address (#8003).
  const [searchParams] = useSearchParams()
  const askedStatus = searchParams.get('status')
  const list = usePaginatedQuery<AdminOrderDto, OrderListParams>({
    queryKeyBase: [...ADMIN_ORDERS_KEY],
    fetchFn: ({ status, refund, page }) =>
      getAdminOrders(status, page ?? 1, refundStatuses(refund)),
    initialParams: {
      page: 1,
      status: ORDER_STATUSES.includes(askedStatus as OrderStatus)
        ? (askedStatus as OrderStatus)
        : null,
      refund: searchParams.get('refund') === 'unsettled' ? 'unsettled' : null,
    },
  })
  const { status, refund } = list.params
  const exportCsv = useMutation({
    mutationFn: () => exportAdminOrders(status, refundStatuses(refund)),
    onSuccess: csv =>
      downloadCsv(
        csv,
        `${copy.exportFilePrefix}${irishToday()}${copy.exportFileSuffix}`
      ),
    onError: failure =>
      setError(`${copy.exportFailed} ${problemMessage(failure)}`),
  })

  function saved(order: AdminOrderDto, message: string): void {
    setError(null)
    setNotice(message)
    // Other filters and pages may now list it differently: mark them stale, but show the saved copy at once.
    void queryClient.invalidateQueries({
      queryKey: ADMIN_ORDERS_KEY,
      refetchType: 'none',
    })
    queryClient.setQueriesData<PaginatedResponse<AdminOrderDto>>(
      { queryKey: ADMIN_ORDERS_KEY },
      page =>
        page && {
          ...page,
          data: page.data.map(row => (row.id === order.id ? order : row)),
        }
    )
    // A refund puts stock back on the shelf: the Products tab reads it again.
    void queryClient.invalidateQueries({ queryKey: ADMIN_PRODUCTS_KEY })
  }

  const orders = list.data ?? []
  // Front desk is sent no amounts, so it gets no total column (#9107).
  const showsTotals = orders.some(order => typeof order.totalCents === 'number')
  let body: JSX.Element
  if (list.isLoading) {
    body = <LoadingState />
  } else if (list.error) {
    body = (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void list.refetch()}
      />
    )
  } else if (orders.length === 0) {
    body = (
      <p
        className="text-sm text-fg-subtle"
        data-testid={MerchAdminOrderTestIds.EMPTY}
      >
        {copy.empty}
      </p>
    )
  } else {
    body = (
      <div className="overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline">
        <table
          className="w-full"
          aria-label={copy.ariaLabel}
          data-testid={MerchAdminOrderTestIds.LIST}
        >
          <thead className="border-b border-hairline">
            <tr>
              <th scope="col" className={headClass}>
                {copy.orderColumn}
              </th>
              <th scope="col" className={headClass}>
                {copy.itemsColumn}
              </th>
              {showsTotals && (
                <th scope="col" className={headClass}>
                  {copy.totalColumn}
                </th>
              )}
              <th scope="col" className={headClass}>
                {copy.shopperColumn}
              </th>
              <th scope="col" className={headClass}>
                {copy.statusColumn}
              </th>
              <th scope="col" className={headClass}>
                {copy.actionsColumn}
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-hairline">
            {orders.map(order => (
              <tr key={order.id} data-testid={MerchAdminOrderTestIds.ROW}>
                <td className={cellClass}>
                  <span
                    className="block font-semibold"
                    data-testid={MerchAdminOrderTestIds.ROW_NUMBER}
                  >
                    {order.number}
                  </span>
                  <span className="block text-fg-subtle">
                    {formatDate(order.createdAt)}
                  </span>
                </td>
                <td className={cellClass}>
                  <ul>
                    {order.lines.map(line => (
                      <li key={`${line.productId}-${line.sizeId}`}>
                        {copy.item(
                          line.productName,
                          line.sizeId,
                          line.quantity
                        )}
                      </li>
                    ))}
                  </ul>
                </td>
                {showsTotals && (
                  <td className={cellClass}>
                    <span className="block font-semibold">
                      {typeof order.totalCents === 'number' &&
                        formatPrice(order.totalCents, order.currency)}
                    </span>
                    {typeof order.deliveryCents === 'number' &&
                      order.deliveryCents > 0 && (
                        <span className="block text-fg-subtle">
                          {copy.delivery(
                            formatPrice(order.deliveryCents, order.currency)
                          )}
                        </span>
                      )}
                  </td>
                )}
                <td
                  className={cellClass}
                  data-testid={MerchAdminOrderTestIds.ROW_SHOPPER}
                >
                  {order.channel === 'POS' || !order.address ? (
                    <span className="block font-semibold">
                      {copy.soldAtDesk}
                    </span>
                  ) : (
                    <address className="not-italic">
                      <span className="block font-semibold">
                        {order.address.name}
                      </span>
                      <span className="block">{order.email}</span>
                      {order.address.phone && (
                        <span className="block">{order.address.phone}</span>
                      )}
                      <span className="block text-fg-subtle">
                        {[
                          order.address.line1,
                          order.address.line2,
                          order.address.town,
                          order.address.county,
                          order.address.postcode,
                          order.address.country,
                        ]
                          .filter(Boolean)
                          .join(', ')}
                      </span>
                    </address>
                  )}
                </td>
                <td className={cellClass}>
                  <Badge
                    text={statusLabel(order)}
                    colorScheme={STATUS_COLOURS[order.status]}
                    data-testid={MerchAdminOrderTestIds.ROW_STATUS}
                  />
                  {order.refund && (
                    <span
                      className="mt-1 block text-xs text-fg-subtle"
                      data-testid={MerchAdminOrderTestIds.ROW_REFUND}
                    >
                      {copy.refundStatuses[order.refund.status]}
                    </span>
                  )}
                  {order.dispatch?.trackingReference && (
                    <span className="mt-1 block text-xs text-fg-subtle">
                      {copy.tracking(order.dispatch.trackingReference)}
                    </span>
                  )}
                  {order.paymentUnconfirmed && (
                    <span className="mt-1 block text-xs font-semibold text-danger-600 dark:text-danger-400">
                      {copy.paymentUnconfirmed}
                    </span>
                  )}
                  {order.releasedAt && (
                    <span className="mt-1 block text-xs text-fg-subtle">
                      {copy.released}
                    </span>
                  )}
                </td>
                <td className={cellClass}>
                  <OrderRowActions
                    order={order}
                    onSaved={saved}
                    onError={message => {
                      setNotice(null)
                      setError(message)
                    }}
                  />
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    )
  }

  return (
    <section aria-labelledby="admin-orders-heading" className="space-y-4">
      <h2 id="admin-orders-heading" className="text-xl font-bold text-fg">
        {copy.heading}
      </h2>
      <p className="text-sm text-fg-subtle">{copy.intro}</p>
      <div className="flex flex-wrap items-end gap-4">
        <SelectField
          id="admin-orders-status"
          label={copy.filterLabel}
          value={status ?? ''}
          onChange={value =>
            list.updateFilters({
              status: value === '' ? null : (value as OrderStatus),
            })
          }
          options={ORDER_STATUSES.map(value => ({
            value,
            label: copy.statuses[value],
          }))}
          placeholder={copy.allStatuses}
          dataTestId={MerchAdminOrderTestIds.FILTER}
          className="w-56"
        />
        <SelectField
          id="admin-orders-refund"
          label={copy.refundFilterLabel}
          value={refund ?? ''}
          onChange={value =>
            list.updateFilters({
              refund: value === 'unsettled' ? 'unsettled' : null,
            })
          }
          options={[{ value: 'unsettled', label: copy.unsettledRefunds }]}
          placeholder={copy.anyRefund}
          dataTestId={MerchAdminOrderTestIds.REFUND_FILTER}
          className="w-56"
        />
        <Button
          variant="outline"
          disabled={exportCsv.isPending}
          onClick={() => exportCsv.mutate()}
          data-testid={MerchAdminOrderTestIds.EXPORT}
        >
          {exportCsv.isPending ? copy.exporting : copy.export}
        </Button>
      </div>
      {notice && (
        <p
          role="status"
          className="text-sm text-fg-subtle"
          data-testid={MerchAdminOrderTestIds.NOTICE}
        >
          {notice}
        </p>
      )}
      {error && (
        <p
          role="alert"
          className="text-sm text-danger-600 dark:text-danger-400"
          data-testid={MerchAdminOrderTestIds.ERROR}
        >
          {error}
        </p>
      )}
      {body}
      {list.pagination && (
        <Pagination
          currentPage={list.currentPage}
          pagination={list.pagination}
          onPageChange={list.handlePageChange}
        />
      )}
    </section>
  )
}
