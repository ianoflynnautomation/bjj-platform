package com.bjjeire.api.booking;

import com.bjjeire.api.account.AccountIdentity;
import com.bjjeire.api.booking.BookingDtos.BookCommand;
import com.bjjeire.api.booking.BookingDtos.BookPrivateCommand;
import com.bjjeire.api.booking.BookingDtos.BookingDto;
import com.bjjeire.api.booking.BookingDtos.BookingRulesDto;
import com.bjjeire.api.booking.BookingDtos.PrivateSlotDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** A signed-in member's bookings, and those of the people they pay for or look after (spec 010 slice S7). */
@RestController
@SecurityRequirement(name = "BearerAuth")
public class MeBookingController {
    private final BookingService bookings;

    /** @param bookings booking */
    public MeBookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    /** @param jwt the account token @return their bookings and their family's, from the last 30 days on */
    @GetMapping(ApiRoutes.ME_BOOKING)
    @AiTool(kind = "read", summary = "Read the signed-in member's bookings")
    public List<BookingDto> mine(@AuthenticationPrincipal Jwt jwt) {
        return bookings.mine(AccountIdentity.from(jwt).subject());
    }

    /** @param jwt the account token @param command the session @return the booking, booked or waitlisted */
    @PostMapping(ApiRoutes.ME_BOOKING)
    @Operation(
            description = "Books a place. A full session is 409 urn:bjjeire:session-full with waitlist true; send"
                    + " waitlist true to join it. There is no Idempotency-Key: a second booking of the same session is"
                    + " 409 urn:bjjeire:already-booked.")
    @AiTool(kind = "write", confirm = true, summary = "Book a class or join its waitlist")
    public ResponseEntity<BookingDto> book(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BookCommand command) {
        BookingDto booked = bookings.book(AccountIdentity.from(jwt).subject(), command);
        return ResponseEntity.created(URI.create(ApiRoutes.ME_BOOKING + "/" + booked.id()))
                .body(booked);
    }

    /** @param jwt the account token @param id the booking @return the booking after the location's rule */
    @DeleteMapping(ApiRoutes.ME_BOOKING + "/{id}")
    @Operation(
            description = "Cancels under the location's rule: inside the window it is lateCancelled, and a fee or"
                    + " a class-pack credit may apply. A second cancel is 409.")
    @AiTool(kind = "write", confirm = true, summary = "Cancel a booking")
    public BookingDto cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable @ValidObjectId String id) {
        return bookings.cancelMine(AccountIdentity.from(jwt).subject(), id);
    }

    /** @param locationId the location @return the cancellation rule shown before booking */
    @GetMapping(ApiRoutes.ME_BOOKING + "/rules/{locationId}")
    @AiTool(kind = "read", summary = "Read a location's cancellation rule")
    public BookingRulesDto rules(@PathVariable @ValidObjectId String locationId) {
        return bookings.memberRules(locationId);
    }

    /** @param locationId the location @return open private-lesson times */
    @GetMapping(ApiRoutes.ME_BOOKING + "/private-slot")
    @AiTool(kind = "read", summary = "List open private-lesson times")
    public List<PrivateSlotDto> openSlots(@RequestParam @ValidObjectId String locationId) {
        return bookings.openSlots(locationId);
    }

    /** @param jwt the account token @param slotId the time @param command who it is for @return the booking */
    @PostMapping(ApiRoutes.ME_BOOKING + "/private-slot/{slotId}")
    @Operation(description = "Books a private lesson. A time already taken is 409 urn:bjjeire:slot-taken.")
    @AiTool(kind = "write", confirm = true, summary = "Book a private lesson")
    public ResponseEntity<BookingDto> bookPrivate(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable @ValidObjectId String slotId,
            @Valid @RequestBody(required = false) BookPrivateCommand command) {
        BookingDto booked = bookings.bookPrivate(AccountIdentity.from(jwt).subject(), slotId, command);
        return ResponseEntity.created(URI.create(ApiRoutes.ME_BOOKING + "/" + booked.id()))
                .body(booked);
    }
}
