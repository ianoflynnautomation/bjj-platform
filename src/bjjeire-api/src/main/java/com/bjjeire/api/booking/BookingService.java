package com.bjjeire.api.booking;

import com.bjjeire.api.booking.BookingDtos.BookCommand;
import com.bjjeire.api.booking.BookingDtos.BookPrivateCommand;
import com.bjjeire.api.booking.BookingDtos.BookingDto;
import com.bjjeire.api.booking.BookingDtos.BookingRulesDto;
import com.bjjeire.api.booking.BookingDtos.PrivateSlotDto;
import com.bjjeire.api.booking.BookingDtos.SaveBookingRulesCommand;
import com.bjjeire.api.booking.BookingDtos.SavePrivateSlotCommand;
import com.bjjeire.api.booking.BookingDtos.TrialCommand;
import com.bjjeire.api.booking.BookingDtos.TrialResultDto;
import com.bjjeire.api.booking.BookingDtos.TrialSessionDto;
import java.time.LocalDate;
import java.util.List;

/** Class places, the waitlist, private lessons and trials (spec 010 slice S7). */
public interface BookingService {
    /** @return bookings of the caller and of everyone they pay for or look after, where Booking is on */
    List<BookingDto> mine(String athleteId);

    /**
     * Books a place, or joins the waitlist when asked and the session is full.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code session-full} with {@code waitlist},
     *     {@code booking-off}, {@code already-booked}; 403 when the member is not the caller's
     */
    BookingDto book(String athleteId, BookCommand command);

    /** Cancels one of the caller's bookings under the location's rule. */
    BookingDto cancelMine(String athleteId, String bookingId);

    /** @return the rule a member is shown before booking at the location */
    BookingRulesDto memberRules(String locationId);

    /** @return open private-lesson times at the location, soonest first */
    List<PrivateSlotDto> openSlots(String locationId);

    /** Books a private lesson; paid through billing where Billing is on, otherwise marked to pay. */
    BookingDto bookPrivate(String athleteId, String slotId, BookPrivateCommand command);

    /** @return a session's class list, trials included, for staff */
    List<BookingDto> classList(String sessionId);

    /** Staff cancel a booking for a member: no late rule applies, any credit comes back. */
    BookingDto cancelByStaff(String bookingId);

    BookingRulesDto rules(String locationId);

    BookingRulesDto saveRules(String locationId, SaveBookingRulesCommand command);

    /** @return upcoming private-lesson times at the location, any state */
    List<PrivateSlotDto> slots(String locationId);

    PrivateSlotDto createSlot(SavePrivateSlotCommand command);

    /** Removes an open slot. A booked one is 409. */
    void deleteSlot(String slotId);

    /** @return sessions a visitor may book a trial in during the week from {@code from} */
    List<TrialSessionDto> trialWeek(String locationId, LocalDate from);

    /**
     * Books a visitor's trial and mails them.
     *
     * @throws org.springframework.web.server.ResponseStatusException 409 {@code trial-limit}, {@code session-full},
     *     {@code booking-off}
     */
    TrialResultDto bookTrial(TrialCommand command);
}
