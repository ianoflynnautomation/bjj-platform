package com.bjjeire.api.pos;

import com.bjjeire.api.pos.PosDtos.CardPaymentCommand;
import com.bjjeire.api.pos.PosDtos.CloseTillDayCommand;
import com.bjjeire.api.pos.PosDtos.PairReaderCommand;
import com.bjjeire.api.pos.PosDtos.PosCatalogueDto;
import com.bjjeire.api.pos.PosDtos.PosItemDto;
import com.bjjeire.api.pos.PosDtos.PosReaderDto;
import com.bjjeire.api.pos.PosDtos.ReceiptCommand;
import com.bjjeire.api.pos.PosDtos.SaleDto;
import com.bjjeire.api.pos.PosDtos.SavePosItemCommand;
import com.bjjeire.api.pos.PosDtos.StartSaleCommand;
import com.bjjeire.api.pos.PosDtos.TillDayDto;
import java.util.List;

/** Selling at the front desk (spec 010 slice S9, US6). Money goes only through {@code billing} (ADR-0033). */
public interface PosService {
    /** @return what the desk can sell at the location, with its paired readers */
    PosCatalogueDto catalogue(String locationId);

    /**
     * Starts a sale and prices it with the location's tax rules (#9250). The location's till day opens with its first
     * sale.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code till-closed} after the day was closed,
     *     409 {@code out-of-stock} when a product size is short
     */
    SaleDto start(StartSaleCommand command);

    SaleDto get(String saleId);

    /** @return the location's sales of one day, the location's today when {@code day} is null, newest first */
    List<SaleDto> list(String locationId, String day);

    /** @return the completed sale; cash needs no processor */
    SaleDto payCash(String saleId);

    /** @return the sale waiting on the reader; it completes when the processor's event is read back by id */
    SaleDto payCard(String saleId, CardPaymentCommand command);

    /** @return the cancelled sale; a reader payment is cancelled at the processor first */
    SaleDto cancel(String saleId);

    /** @return the sale with the receipt's time; only a completed sale has a receipt (#9252) */
    SaleDto sendReceipt(String saleId, ReceiptCommand command);

    List<PosItemDto> items(String locationId);

    PosItemDto createItem(SavePosItemCommand command);

    PosItemDto updateItem(String id, SavePosItemCommand command);

    List<PosReaderDto> readers(String locationId);

    PosReaderDto pairReader(PairReaderCommand command);

    void unpairReader(String id);

    /** @return the location's till day for {@code day}, today when null; figures worked out now while it is open */
    TillDayDto tillDay(String locationId, String day);

    /** @return the closed till day with its fixed figures (#9253) */
    TillDayDto closeTillDay(String id, CloseTillDayCommand command);
}
