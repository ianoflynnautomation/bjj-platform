import {
  useMutation,
  useQuery,
  useQueryClient,
  type UseMutationResult,
  type UseQueryResult,
} from '@tanstack/react-query'
import { featureLocationsQueryOptions } from '@/features/feature-flags'
import type {
  CloseTillDayCommand,
  PairReaderCommand,
  PosCatalogueDto,
  PosItemDto,
  PosReaderDto,
  ReceiptCommand,
  SaleDto,
  SavePosItemCommand,
  StartSaleCommand,
  TillDayDto,
} from '@/types/pos'
import {
  cancelSale,
  closeTillDay,
  createItem,
  getCatalogue,
  getItems,
  getSale,
  getSales,
  getTillDay,
  pairReader,
  payCard,
  payCash,
  sendReceipt,
  startSale,
} from '../api/pos-api'
import {
  POS_CATALOGUE_KEY,
  POS_ITEMS_KEY,
  POS_SALE_KEY,
  POS_SALES_KEY,
  TILL_DAY_KEY,
} from '../api/query-keys'

/** How often a sale waiting on the reader is read again, in milliseconds. */
export const READER_POLL_MS = 2000

/** Locations where Point of sale is on, sorted. Empty until the switches load. */
export function usePosLocations(): { ids: string[]; isPending: boolean } {
  const locations = useQuery(featureLocationsQueryOptions())
  const ids = Object.entries(locations.data ?? {})
    .filter(([, flags]) => flags.PointOfSale === true)
    .map(([id]) => id)
    .sort()
  return { ids, isPending: locations.isPending }
}

export function useCatalogue(
  locationId: string
): UseQueryResult<PosCatalogueDto> {
  return useQuery({
    queryKey: [...POS_CATALOGUE_KEY, locationId],
    queryFn: () => getCatalogue(locationId),
    enabled: locationId !== '',
    retry: false,
  })
}

/** One sale, read again every few seconds while it waits on the reader (#9250). */
export function useSale(saleId: string | null): UseQueryResult<SaleDto> {
  return useQuery({
    queryKey: [...POS_SALE_KEY, saleId],
    queryFn: () => getSale(saleId ?? ''),
    enabled: saleId !== null,
    retry: false,
    refetchInterval: query =>
      query.state.data?.state === 'awaitingReader' ? READER_POLL_MS : false,
  })
}

export function useSales(locationId: string): UseQueryResult<SaleDto[]> {
  return useQuery({
    queryKey: [...POS_SALES_KEY, locationId],
    queryFn: () => getSales(locationId),
    enabled: locationId !== '',
    retry: false,
  })
}

export function useTillDay(
  locationId: string,
  enabled: boolean
): UseQueryResult<TillDayDto> {
  return useQuery({
    queryKey: [...TILL_DAY_KEY, locationId],
    queryFn: () => getTillDay(locationId),
    enabled: enabled && locationId !== '',
    retry: false,
  })
}

export function useItems(
  locationId: string,
  enabled: boolean
): UseQueryResult<PosItemDto[]> {
  return useQuery({
    queryKey: [...POS_ITEMS_KEY, locationId],
    queryFn: () => getItems(locationId),
    enabled: enabled && locationId !== '',
    retry: false,
  })
}

function useRefreshTill(): (sale: SaleDto) => Promise<void> {
  const client = useQueryClient()
  return async sale => {
    client.setQueryData([...POS_SALE_KEY, sale.id], sale)
    await Promise.all([
      client.invalidateQueries({ queryKey: POS_SALES_KEY }),
      client.invalidateQueries({ queryKey: TILL_DAY_KEY }),
      client.invalidateQueries({ queryKey: POS_CATALOGUE_KEY }),
    ])
  }
}

export function useStartSale(): UseMutationResult<
  SaleDto,
  Error,
  StartSaleCommand
> {
  const refresh = useRefreshTill()
  return useMutation({ mutationFn: startSale, onSuccess: refresh })
}

export function usePayCash(): UseMutationResult<SaleDto, Error, string> {
  const refresh = useRefreshTill()
  return useMutation({ mutationFn: payCash, onSuccess: refresh })
}

export function usePayCard(): UseMutationResult<
  SaleDto,
  Error,
  { saleId: string; readerId: string }
> {
  const refresh = useRefreshTill()
  return useMutation({
    mutationFn: ({ saleId, readerId }) => payCard(saleId, { readerId }),
    onSuccess: refresh,
  })
}

export function useCancelSale(): UseMutationResult<SaleDto, Error, string> {
  const refresh = useRefreshTill()
  return useMutation({ mutationFn: cancelSale, onSuccess: refresh })
}

export function useSendReceipt(): UseMutationResult<
  SaleDto,
  Error,
  { saleId: string; command: ReceiptCommand }
> {
  const refresh = useRefreshTill()
  return useMutation({
    mutationFn: ({ saleId, command }) => sendReceipt(saleId, command),
    onSuccess: refresh,
  })
}

export function useCloseTillDay(): UseMutationResult<
  TillDayDto,
  Error,
  { id: string; command: CloseTillDayCommand }
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: ({ id, command }) => closeTillDay(id, command),
    onSuccess: day =>
      client.setQueryData([...TILL_DAY_KEY, day.locationId], day),
  })
}

export function useCreateItem(): UseMutationResult<
  PosItemDto,
  Error,
  SavePosItemCommand
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: createItem,
    onSuccess: () =>
      Promise.all([
        client.invalidateQueries({ queryKey: POS_ITEMS_KEY }),
        client.invalidateQueries({ queryKey: POS_CATALOGUE_KEY }),
      ]),
  })
}

export function usePairReader(): UseMutationResult<
  PosReaderDto,
  Error,
  PairReaderCommand
> {
  const client = useQueryClient()
  return useMutation({
    mutationFn: pairReader,
    onSuccess: () => client.invalidateQueries({ queryKey: POS_CATALOGUE_KEY }),
  })
}
