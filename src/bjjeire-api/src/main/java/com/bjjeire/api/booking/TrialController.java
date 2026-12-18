package com.bjjeire.api.booking;

import com.bjjeire.api.booking.BookingDtos.TrialCommand;
import com.bjjeire.api.booking.BookingDtos.TrialResultDto;
import com.bjjeire.api.booking.BookingDtos.TrialSessionDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** A visitor's trial class from the gym's public page (#9244). No token. */
@RestController
@RequestMapping(ApiRoutes.TRIAL)
public class TrialController {
    private final BookingService bookings;

    /** @param bookings booking */
    public TrialController(BookingService bookings) {
        this.bookings = bookings;
    }

    /** @param locationId the location @param from the first day, or today @return sessions open to a trial */
    @GetMapping
    @AiTool(kind = "read", summary = "List classes a visitor can book a trial in")
    public List<TrialSessionDto> week(
            @RequestParam @ValidObjectId String locationId, @RequestParam(required = false) LocalDate from) {
        return bookings.trialWeek(locationId, from);
    }

    /** @param command the session, a name and an email @return the trial */
    @PostMapping
    @Operation(
            description = "Books a visitor's trial and mails a confirmation. The owner's trial limit per email and"
                    + " location is 409 urn:bjjeire:trial-limit; a full class is 409 urn:bjjeire:session-full. The"
                    + " global rate limit applies.")
    @AiTool(kind = "write", confirm = true, summary = "Book a trial class for a visitor")
    public ResponseEntity<TrialResultDto> book(@Valid @RequestBody TrialCommand command) {
        TrialResultDto booked = bookings.bookTrial(command);
        return ResponseEntity.created(URI.create(ApiRoutes.TRIAL + "/" + booked.bookingId()))
                .body(booked);
    }
}
