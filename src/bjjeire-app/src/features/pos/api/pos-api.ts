import { API_RESOURCE_ROUTES } from '@/config/api-routes'
import { api } from '@/lib/api-client'
import type {
  CardPaymentCommand,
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

const admin = API_RESOURCE_ROUTES.posAdmin

const sale = (id: string): string => `${admin}/sale/${encodeURIComponent(id)}`

export const getCatalogue = (locationId: string): Promise<PosCatalogueDto> =>
  api.get(`${admin}/catalogue`, { params: { locationId } })

export const startSale = (command: StartSaleCommand): Promise<SaleDto> =>
  api.post(`${admin}/sale`, command)

export const getSale = (id: string): Promise<SaleDto> => api.get(sale(id))

export const getSales = (locationId: string): Promise<SaleDto[]> =>
  api.get(`${admin}/sale`, { params: { locationId } })

export const payCash = (id: string): Promise<SaleDto> =>
  api.post(`${sale(id)}/cash`, {})

export const payCard = (
  id: string,
  command: CardPaymentCommand
): Promise<SaleDto> => api.post(`${sale(id)}/card`, command)

export const cancelSale = (id: string): Promise<SaleDto> =>
  api.post(`${sale(id)}/cancel`, {})

export const sendReceipt = (
  id: string,
  command: ReceiptCommand
): Promise<SaleDto> => api.post(`${sale(id)}/receipt`, command)

export const getTillDay = (locationId: string): Promise<TillDayDto> =>
  api.get(`${admin}/till-day`, { params: { locationId } })

export const closeTillDay = (
  id: string,
  command: CloseTillDayCommand
): Promise<TillDayDto> =>
  api.post(`${admin}/till-day/${encodeURIComponent(id)}/close`, command)

export const getItems = (locationId: string): Promise<PosItemDto[]> =>
  api.get(`${admin}/item`, { params: { locationId } })

export const createItem = (command: SavePosItemCommand): Promise<PosItemDto> =>
  api.post(`${admin}/item`, command)

export const pairReader = (command: PairReaderCommand): Promise<PosReaderDto> =>
  api.post(`${admin}/reader`, command)
