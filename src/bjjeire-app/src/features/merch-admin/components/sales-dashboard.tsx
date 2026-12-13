import { useState, type JSX } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Badge } from '@/components/ui/badge/badge'
import { FormField } from '@/components/ui/form/form-field'
import { SelectField } from '@/components/ui/form/select-field'
import ErrorState from '@/components/ui/state/error-state'
import LoadingState from '@/components/ui/state/loading-state'
import { uiContent } from '@/config/ui-content'
import { MerchAdminDashboardTestIds } from '@/constants/merchDataTestIds'
import { formatPrice } from '@/features/merch/utils/merch-format'
import {
  DASHBOARD_PERIODS,
  type DashboardCurrencyDto,
  type DashboardDto,
  type DashboardPeriod,
  type DashboardStockDto,
} from '@/types/orders'
import { getDashboard } from '../api/merch-admin-api'
import { ADMIN_DASHBOARD_KEY } from '../api/query-keys'

const { dashboard: copy } = uiContent.merchAdmin

const cellClass = 'px-3 py-3 align-top text-sm text-fg'
const numberClass =
  'px-3 py-3 align-top text-right text-sm text-fg tabular-nums'
const headClass =
  'px-3 py-2 text-left text-xs font-semibold uppercase tracking-wider text-fg-subtle'
const numberHeadClass = `${headClass} text-right`
// A table with no link or button that scrolls sideways on a phone: its frame takes focus so the
// keyboard can scroll it (axe scrollable-region-focusable, #9194).
const tableFrame =
  'overflow-x-auto rounded-xl bg-surface-solid ring-1 ring-hairline focus:outline-none focus-visible:ring-2 focus-visible:ring-ring-focus'

/** Today in Ireland as YYYY-MM-DD: the API's periods are Irish days. */
function irishToday(): string {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Europe/Dublin',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(new Date())
}

interface TotalProps {
  label: string
  value: string
  hint?: string
}

/** One figure for the period, in the admin overview's card style. */
const Total = function Total({ label, value, hint }: TotalProps): JSX.Element {
  return (
    <li
      className="flex flex-col gap-1 rounded-xl bg-surface-solid p-4 ring-1 ring-hairline"
      data-testid={MerchAdminDashboardTestIds.TOTAL}
    >
      <span className="text-sm font-semibold text-fg-muted">{label}</span>
      <span
        className="text-3xl font-bold text-fg tabular-nums"
        data-testid={MerchAdminDashboardTestIds.TOTAL_VALUE}
      >
        {value}
      </span>
      {hint && <span className="text-xs text-fg-subtle">{hint}</span>}
    </li>
  )
}

function stockStatus(row: DashboardStockDto): JSX.Element {
  if (row.soldOut) {
    return <Badge text={copy.soldOut} colorScheme="red" />
  }
  if (row.low) {
    return <Badge text={copy.low} colorScheme="amber" />
  }
  return <span className="text-fg-subtle">{copy.inStock}</span>
}

/** One currency's figures. A response with no split falls back to the single total. */
function moneyGroups(dashboard: DashboardDto): DashboardCurrencyDto[] {
  if (dashboard.byCurrency && dashboard.byCurrency.length > 0) {
    return dashboard.byCurrency
  }
  return [
    {
      currency: dashboard.currency,
      orders: dashboard.orders,
      takenCents: dashboard.takenCents,
      refundedCents: dashboard.refundedCents,
      netCents: dashboard.netCents,
      byProduct: dashboard.byProduct,
    },
  ]
}

interface CurrencyFiguresProps {
  group: DashboardCurrencyDto
  /** One period keeps the existing heading id. Several currencies each need their own. */
  sellersId: string
}

/** Totals and best sellers for one currency, so euro cents and dollar cents stay apart (#9113). */
const CurrencyFigures = function CurrencyFigures({
  group,
  sellersId,
}: CurrencyFiguresProps): JSX.Element {
  const money = (cents: number): string => formatPrice(cents, group.currency)
  return (
    <>
      <ul
        aria-label={copy.totalsLabel}
        className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4"
      >
        <Total label={copy.orders} value={String(group.orders)} />
        <Total
          label={copy.taken}
          value={money(group.takenCents)}
          hint={copy.takenHint}
        />
        <Total label={copy.refunded} value={money(group.refundedCents)} />
        <Total label={copy.net} value={money(group.netCents)} />
      </ul>

      <section aria-labelledby={sellersId} className="space-y-3">
        <h2 id={sellersId} className="text-lg font-bold text-fg">
          {copy.bestSellers}
        </h2>
        {group.byProduct.length === 0 ? (
          <p
            className="text-sm text-fg-subtle"
            data-testid={MerchAdminDashboardTestIds.NO_SALES}
          >
            {copy.noSales}
          </p>
        ) : (
          <div
            className={tableFrame}
            role="region"
            aria-label={copy.bestSellersLabel}
            tabIndex={0}
          >
            <table
              className="w-full"
              aria-label={copy.bestSellersLabel}
              data-testid={MerchAdminDashboardTestIds.BEST_SELLERS}
            >
              <thead className="border-b border-hairline">
                <tr>
                  <th scope="col" className={headClass}>
                    {copy.productColumn}
                  </th>
                  <th scope="col" className={headClass}>
                    {copy.sizesColumn}
                  </th>
                  <th scope="col" className={numberHeadClass}>
                    {copy.unitsColumn}
                  </th>
                  <th scope="col" className={numberHeadClass}>
                    {copy.moneyColumn}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline">
                {group.byProduct.map(product => (
                  <tr
                    key={product.productId}
                    data-testid={MerchAdminDashboardTestIds.BEST_SELLER_ROW}
                  >
                    <th
                      scope="row"
                      className={`${cellClass} text-left font-semibold`}
                    >
                      {product.name}
                    </th>
                    <td className={cellClass}>
                      <ul className="flex flex-wrap gap-x-3">
                        {product.bySize.map(size => (
                          <li key={size.sizeId}>
                            {copy.size(
                              size.sizeId,
                              size.units,
                              money(size.cents)
                            )}
                          </li>
                        ))}
                      </ul>
                    </td>
                    <td
                      className={numberClass}
                      data-testid={MerchAdminDashboardTestIds.UNITS}
                    >
                      {product.units}
                    </td>
                    <td className={numberClass}>{money(product.cents)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  )
}

interface FiguresProps {
  dashboard: DashboardDto
}

/** The totals, best sellers and stock of one period, as the API worked them out (#6022 to #6024). */
const Figures = function Figures({ dashboard }: FiguresProps): JSX.Element {
  const groups = moneyGroups(dashboard)
  return (
    <div className="space-y-8">
      <p
        className="text-sm text-fg-subtle"
        data-testid={MerchAdminDashboardTestIds.RANGE}
      >
        {copy.range(dashboard.from, dashboard.to)}
      </p>
      {groups.map(group => (
        <CurrencyFigures
          key={group.currency}
          group={group}
          sellersId={
            groups.length === 1
              ? 'dashboard-best-sellers'
              : `dashboard-best-sellers-${group.currency}`
          }
        />
      ))}

      <section aria-labelledby="dashboard-stock" className="space-y-3">
        <h2 id="dashboard-stock" className="text-lg font-bold text-fg">
          {copy.stock}
        </h2>
        <p className="text-sm text-fg-subtle">
          {copy.lowHint(dashboard.lowStockLevel)}
        </p>
        {dashboard.stock.length === 0 ? (
          <p className="text-sm text-fg-subtle">{copy.noProducts}</p>
        ) : (
          <div
            className={tableFrame}
            role="region"
            aria-label={copy.stockLabel}
            tabIndex={0}
          >
            <table
              className="w-full"
              aria-label={copy.stockLabel}
              data-testid={MerchAdminDashboardTestIds.STOCK}
            >
              <thead className="border-b border-hairline">
                <tr>
                  <th scope="col" className={headClass}>
                    {copy.productColumn}
                  </th>
                  <th scope="col" className={headClass}>
                    {copy.sizeColumn}
                  </th>
                  <th scope="col" className={numberHeadClass}>
                    {copy.leftColumn}
                  </th>
                  <th scope="col" className={headClass}>
                    {copy.statusColumn}
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-hairline">
                {dashboard.stock.map(row => (
                  <tr
                    key={`${row.productId}-${row.sizeId}`}
                    data-testid={MerchAdminDashboardTestIds.STOCK_ROW}
                  >
                    <th
                      scope="row"
                      className={`${cellClass} text-left font-semibold`}
                    >
                      {row.name}
                    </th>
                    <td className={cellClass}>{row.sizeId}</td>
                    <td className={numberClass}>{row.available}</td>
                    <td
                      className={cellClass}
                      data-testid={MerchAdminDashboardTestIds.STOCK_STATUS}
                    >
                      {stockStatus(row)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </div>
  )
}

/**
 * The organiser's sales and stock dashboard (User Story 6). Today unless another period is picked; two dates are
 * asked for only once both are filled in and in order. The API does the sums, so they match the orders list (FR-026).
 */
export const SalesDashboard = function SalesDashboard(): JSX.Element {
  const [period, setPeriod] = useState<DashboardPeriod>('TODAY')
  const [from, setFrom] = useState('')
  const [to, setTo] = useState('')
  const custom = period === 'CUSTOM'
  const bothDates = custom && from !== '' && to !== ''
  const datesBackwards = bothDates && from > to
  // ISO dates compare as text. The API refuses these with a 400, so ask for nothing and say why.
  const datesOutOfRange =
    bothDates &&
    !datesBackwards &&
    (from < copy.earliestDate || to > irishToday())
  const ready = !custom || (bothDates && !datesBackwards && !datesOutOfRange)
  const dashboard = useQuery({
    queryKey: [
      ...ADMIN_DASHBOARD_KEY,
      period,
      custom ? from : '',
      custom ? to : '',
    ],
    queryFn: () => getDashboard(period, from, to),
    enabled: ready,
    retry: false,
    // Never from the cache: a refund or sale made on another tab shows on the next visit (FR-026).
    staleTime: 0,
    gcTime: 0,
  })

  let body: JSX.Element | null = null
  if (!ready) {
    body = null
  } else if (dashboard.isLoading) {
    body = <LoadingState />
  } else if (dashboard.isError) {
    body = (
      <ErrorState
        message={copy.loadFailed}
        onRetry={() => void dashboard.refetch()}
      />
    )
  } else if (dashboard.data) {
    body = <Figures dashboard={dashboard.data} />
  }

  return (
    <div className="space-y-6" data-testid={MerchAdminDashboardTestIds.ROOT}>
      <div className="flex flex-wrap items-start gap-4">
        {/* The select's empty choice is Today, the default, so Today is not listed twice. */}
        <SelectField
          id="admin-dashboard-period"
          label={copy.periodLabel}
          value={period === 'TODAY' ? '' : period}
          onChange={value =>
            setPeriod(value === '' ? 'TODAY' : (value as DashboardPeriod))
          }
          options={DASHBOARD_PERIODS.filter(value => value !== 'TODAY').map(
            value => ({ value, label: copy.periods[value] })
          )}
          placeholder={copy.periods.TODAY}
          dataTestId={MerchAdminDashboardTestIds.PERIOD}
          className="min-w-48"
        />
        {custom && (
          <>
            <FormField
              id="admin-dashboard-from"
              label={copy.from}
              type="date"
              value={from}
              onChange={setFrom}
            />
            <FormField
              id="admin-dashboard-to"
              label={copy.to}
              type="date"
              value={to}
              onChange={setTo}
              error={
                datesBackwards
                  ? copy.datesInvalid
                  : datesOutOfRange
                    ? copy.datesOutOfRange
                    : undefined
              }
            />
          </>
        )}
      </div>
      {body}
    </div>
  )
}
