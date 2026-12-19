import type { components } from '@/types/generated/api'
import type {
  CardPaymentCommand,
  CloseTillDayCommand,
  PairReaderCommand,
  PosCatalogueDto,
  PosItemDto,
  PosPlanDto,
  PosProductDto,
  PosReaderDto,
  PosSizeDto,
  ReceiptCommand,
  SaleDto,
  SaleLineCommand,
  SaleLineDto,
  SavePosItemCommand,
  StartSaleCommand,
  TillDayDto,
} from '@/types/pos'

type Schemas = components['schemas']

// Exclude, not a mapped `true | never`: a key the SPA invents must fail the build.
type KeysArePublished<Frontend, Api> =
  Exclude<keyof Frontend, keyof Api> extends never ? true : never

// Separate checks. An intersection of `true` is redundant, and the lint fixer deletes it.
export const posContractOk = [
  true satisfies KeysArePublished<SaleDto, Schemas['SaleDto']>,
  true satisfies KeysArePublished<SaleLineDto, Schemas['SaleLineDto']>,
  true satisfies KeysArePublished<
    StartSaleCommand,
    Schemas['StartSaleCommand']
  >,
  true satisfies KeysArePublished<SaleLineCommand, Schemas['SaleLineCommand']>,
  true satisfies KeysArePublished<
    CardPaymentCommand,
    Schemas['CardPaymentCommand']
  >,
  true satisfies KeysArePublished<ReceiptCommand, Schemas['ReceiptCommand']>,
  true satisfies KeysArePublished<TillDayDto, Schemas['TillDayDto']>,
  true satisfies KeysArePublished<
    CloseTillDayCommand,
    Schemas['CloseTillDayCommand']
  >,
  true satisfies KeysArePublished<PosItemDto, Schemas['PosItemDto']>,
  true satisfies KeysArePublished<
    SavePosItemCommand,
    Schemas['SavePosItemCommand']
  >,
  true satisfies KeysArePublished<PosReaderDto, Schemas['PosReaderDto']>,
  true satisfies KeysArePublished<
    PairReaderCommand,
    Schemas['PairReaderCommand']
  >,
  true satisfies KeysArePublished<PosCatalogueDto, Schemas['PosCatalogueDto']>,
  true satisfies KeysArePublished<PosPlanDto, Schemas['PosPlanDto']>,
  true satisfies KeysArePublished<PosProductDto, Schemas['PosProductDto']>,
  true satisfies KeysArePublished<PosSizeDto, Schemas['PosSizeDto']>,
]
