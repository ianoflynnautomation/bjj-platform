package com.bjjeire.api.pos;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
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
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The front desk's till (spec 010 slice S9): sales, items, readers and the till day. Selling is {@code POS_SELL}; items
 * and readers an owner's or a manager's; the till day {@code TILL_CLOSE}. There is no {@code Idempotency-Key}: starting
 * a sale twice starts two sales, and paying a sale that is no longer open is 409.
 */
@RestController
@RequestMapping(ApiRoutes.POS + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class PosAdminController {
    private final PosService pos;

    /** @param pos point of sale */
    public PosAdminController(PosService pos) {
        this.pos = pos;
    }

    /** @param locationId the location @return plans, products, items and readers the desk can use there */
    @GetMapping("/catalogue")
    @AiTool(kind = "read", summary = "Read what the front desk can sell at a location")
    public PosCatalogueDto catalogue(@RequestParam @ValidObjectId String locationId) {
        return pos.catalogue(locationId);
    }

    /** @param command the lines @return the open sale with its total and tax */
    @PostMapping("/sale")
    @AiTool(kind = "write", confirm = true, summary = "Start a front-desk sale")
    public ResponseEntity<SaleDto> start(@Valid @RequestBody StartSaleCommand command) {
        SaleDto started = pos.start(command);
        return ResponseEntity.created(URI.create(ApiRoutes.POS + "/admin/sale/" + started.id()))
                .body(started);
    }

    /** @param locationId the location @param day {@code yyyy-MM-dd}, the location's today when absent */
    @GetMapping("/sale")
    @AiTool(kind = "read", summary = "List a day's front-desk sales")
    public List<SaleDto> list(
            @RequestParam @ValidObjectId String locationId, @RequestParam(required = false) String day) {
        return pos.list(locationId, day);
    }

    /** @param id the sale @return it, with where its payment stands */
    @GetMapping("/sale/{id}")
    @AiTool(kind = "read", summary = "Read a front-desk sale")
    public SaleDto get(@PathVariable @ValidObjectId String id) {
        return pos.get(id);
    }

    /** @param id an open sale @return the completed sale */
    @PostMapping("/sale/{id}/cash")
    @AiTool(kind = "write", confirm = true, summary = "Record cash for a front-desk sale")
    public SaleDto cash(@PathVariable @ValidObjectId String id) {
        return pos.payCash(id);
    }

    /** @param id an open sale @param command the reader @return the sale waiting on the reader */
    @PostMapping("/sale/{id}/card")
    @AiTool(kind = "write", confirm = true, summary = "Send a front-desk sale to a card reader")
    public SaleDto card(@PathVariable @ValidObjectId String id, @Valid @RequestBody CardPaymentCommand command) {
        return pos.payCard(id, command);
    }

    /** @param id an open sale, or one waiting on the reader @return the cancelled sale */
    @PostMapping("/sale/{id}/cancel")
    @AiTool(kind = "write", confirm = true, summary = "Cancel a front-desk sale")
    public SaleDto cancel(@PathVariable @ValidObjectId String id) {
        return pos.cancel(id);
    }

    /** @param id a completed sale @param command where to send it @return the sale */
    @PostMapping("/sale/{id}/receipt")
    @AiTool(kind = "write", confirm = true, summary = "Email a front-desk sale's receipt")
    public SaleDto receipt(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody(required = false) ReceiptCommand command) {
        return pos.sendReceipt(id, command);
    }

    /** @param locationId the location @return its items, inactive ones included */
    @GetMapping("/item")
    @AiTool(kind = "read", summary = "List front-desk items")
    public List<PosItemDto> items(@RequestParam @ValidObjectId String locationId) {
        return pos.items(locationId);
    }

    /** @param command the item @return it */
    @PostMapping("/item")
    @AiTool(kind = "write", confirm = true, summary = "Add a front-desk item")
    public ResponseEntity<PosItemDto> createItem(@Valid @RequestBody SavePosItemCommand command) {
        PosItemDto created = pos.createItem(command);
        return ResponseEntity.created(URI.create(ApiRoutes.POS + "/admin/item/" + created.id()))
                .body(created);
    }

    /** @param id the item @param command its new values and version @return it */
    @PutMapping("/item/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Change a front-desk item")
    public PosItemDto updateItem(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody SavePosItemCommand command) {
        return pos.updateItem(id, command);
    }

    /** @param locationId the location @return its paired readers */
    @GetMapping("/reader")
    @AiTool(kind = "read", summary = "List card readers paired to a location")
    public List<PosReaderDto> readers(@RequestParam @ValidObjectId String locationId) {
        return pos.readers(locationId);
    }

    /** @param command the reader's id in the payment account @return the paired reader */
    @PostMapping("/reader")
    @AiTool(kind = "write", confirm = true, summary = "Pair a card reader to a location")
    public ResponseEntity<PosReaderDto> pairReader(@Valid @RequestBody PairReaderCommand command) {
        PosReaderDto paired = pos.pairReader(command);
        return ResponseEntity.created(URI.create(ApiRoutes.POS + "/admin/reader/" + paired.id()))
                .body(paired);
    }

    /** @param id the paired reader */
    @DeleteMapping("/reader/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Unpair a card reader")
    public ResponseEntity<Void> unpairReader(@PathVariable @ValidObjectId String id) {
        pos.unpairReader(id);
        return ResponseEntity.noContent().build();
    }

    /** @param locationId the location @param day {@code yyyy-MM-dd}, today when absent @return the till day */
    @GetMapping("/till-day")
    @AiTool(kind = "read", summary = "Read a till day's card and cash totals")
    public TillDayDto tillDay(
            @RequestParam @ValidObjectId String locationId, @RequestParam(required = false) String day) {
        return pos.tillDay(locationId, day);
    }

    /** @param id the open till day @param command the float and the cash counted @return the closed till day */
    @PostMapping("/till-day/{id}/close")
    @AiTool(kind = "write", confirm = true, summary = "Close the till with the cash counted")
    public TillDayDto closeTillDay(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody CloseTillDayCommand command) {
        return pos.closeTillDay(id, command);
    }
}
