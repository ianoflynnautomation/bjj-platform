package com.bjjeire.api.booking;

import com.bjjeire.api.booking.BookingDtos.BookingDto;
import com.bjjeire.api.booking.BookingDtos.BookingRulesDto;
import com.bjjeire.api.booking.BookingDtos.PrivateSlotDto;
import com.bjjeire.api.booking.BookingDtos.SaveBookingRulesCommand;
import com.bjjeire.api.booking.BookingDtos.SavePrivateSlotCommand;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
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

/** Staff booking: class lists, cancelling for a member, the location's rules and private-lesson times. */
@RestController
@RequestMapping(ApiRoutes.BOOKING + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class BookingAdminController {
    private final BookingService bookings;

    /** @param bookings booking */
    public BookingAdminController(BookingService bookings) {
        this.bookings = bookings;
    }

    /** @param sessionId the session @return its bookings, trials and waitlist */
    @GetMapping("/session/{sessionId}")
    @AiTool(kind = "read", summary = "Read a class list with bookings, trials and the waitlist")
    public List<BookingDto> classList(@PathVariable @ValidObjectId String sessionId) {
        return bookings.classList(sessionId);
    }

    /** @param id the booking @return the cancelled booking; no late rule applies */
    @PostMapping("/{id}/cancel")
    @AiTool(kind = "write", confirm = true, summary = "Cancel a booking for a member")
    public BookingDto cancel(@PathVariable @ValidObjectId String id) {
        return bookings.cancelByStaff(id);
    }

    /** @param locationId the location @return its rules, or the defaults */
    @GetMapping("/rules/{locationId}")
    @AiTool(kind = "read", summary = "Read a location's booking rules")
    public BookingRulesDto rules(@PathVariable @ValidObjectId String locationId) {
        return bookings.rules(locationId);
    }

    /** @param locationId the location @param command the rules @return the saved rules */
    @PutMapping("/rules/{locationId}")
    @AiTool(kind = "write", confirm = true, summary = "Change a location's booking rules")
    public BookingRulesDto saveRules(
            @PathVariable @ValidObjectId String locationId, @Valid @RequestBody SaveBookingRulesCommand command) {
        return bookings.saveRules(locationId, command);
    }

    /** @param locationId the location @return upcoming private-lesson times */
    @GetMapping("/private-slot")
    @AiTool(kind = "read", summary = "List private-lesson times")
    public List<PrivateSlotDto> slots(@RequestParam @ValidObjectId String locationId) {
        return bookings.slots(locationId);
    }

    /** @param command the time @return the slot */
    @PostMapping("/private-slot")
    @AiTool(kind = "write", confirm = true, summary = "Offer a private-lesson time")
    public ResponseEntity<PrivateSlotDto> createSlot(@Valid @RequestBody SavePrivateSlotCommand command) {
        PrivateSlotDto created = bookings.createSlot(command);
        return ResponseEntity.created(URI.create(ApiRoutes.BOOKING + "/admin/private-slot/" + created.id()))
                .body(created);
    }

    /** @param id an open slot */
    @DeleteMapping("/private-slot/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Remove an open private-lesson time")
    public ResponseEntity<Void> deleteSlot(@PathVariable @ValidObjectId String id) {
        bookings.deleteSlot(id);
        return ResponseEntity.noContent().build();
    }
}
