package com.bjjeire.api.member;

import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.GymLocations;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.common.ValidObjectId;
import com.bjjeire.api.membership.ManualPaymentDto;
import com.bjjeire.api.membership.MembershipService;
import com.bjjeire.api.membership.OpenMembershipCommand;
import com.bjjeire.api.membership.RecordPaymentCommand;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Staff members, payers and hand payments. */
@RestController
@RequestMapping(ApiRoutes.MEMBER + "/admin")
@SecurityRequirement(name = "BearerAuth")
public class MemberAdminController {
    private final MemberService members;
    private final MembershipService memberships;
    private final GymLocations gymLocations;
    private final TransactionOperations transactions;

    /**
     * @param members members
     * @param memberships plans and payments
     * @param gymLocations where Gym is on
     * @param transactions rolls the member back when the plan does not open
     */
    public MemberAdminController(
            MemberService members,
            MembershipService memberships,
            GymLocations gymLocations,
            TransactionOperations transactions) {
        this.members = members;
        this.memberships = memberships;
        this.gymLocations = gymLocations;
        this.transactions = transactions;
    }

    /** @param command the member, and an optional plan @return the member, active when a plan opened */
    @PostMapping
    @AiTool(kind = "write", confirm = true, summary = "Add a member, and a membership when a plan is named")
    public ResponseEntity<MemberDto> create(@Valid @RequestBody SaveMemberCommand command) {
        MemberDto created = Objects.requireNonNull(transactions.execute(status -> {
            MemberDto member = members.create(command);
            if (command.planId() != null) {
                memberships.open(
                        new OpenMembershipCommand(member.id(), command.planId(), member.homeLocationId(), null));
                member = members.get(member.id());
            }
            return member;
        }));
        return ResponseEntity.created(URI.create(ApiRoutes.MEMBER + "/admin/" + created.id()))
                .body(created);
    }

    /**
     * @param unpaid only members with a pending hand payment
     * @param page 1-based
     * @param pageSize falls back to 20 outside 1–100
     * @return the page
     */
    @GetMapping
    @AiTool(kind = "read", summary = "List members, optionally those with a payment still unpaid")
    public PagedResponse<MemberDto> list(
            @RequestParam(defaultValue = "false") boolean unpaid,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        PaginationRequest request = new PaginationRequest(page, pageSize);
        var locations = gymLocations.openToStaff();
        List<String> onlyIds = unpaid ? memberships.pendingMemberIds(locations) : null;
        return members.list(request, locations, onlyIds);
    }

    /** @param id the member @return the member, including an erased shell */
    @GetMapping("/{id}")
    @AiTool(kind = "read", summary = "Read one member")
    public MemberDto get(@PathVariable @ValidObjectId String id) {
        return members.get(id);
    }

    /** @param id the member @param command the replacement @return the member */
    @PutMapping("/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Replace a member")
    public MemberDto update(@PathVariable @ValidObjectId String id, @Valid @RequestBody SaveMemberCommand command) {
        return members.update(id, command);
    }

    /** @param id the member @return the erased shell */
    @PostMapping("/{id}/erase")
    @AiTool(kind = "write", confirm = true, summary = "Erase a member's personal details and keep the id")
    public MemberDto erase(@PathVariable @ValidObjectId String id) {
        return members.erase(id);
    }

    /**
     * @param id the member
     * @param command the hand payment
     * @return the recorded payment
     */
    @PostMapping("/{id}/payment")
    @AiTool(kind = "write", confirm = true, summary = "Record a cash, bank transfer or other hand payment")
    public ManualPaymentDto payment(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody RecordPaymentCommand command) {
        return memberships.recordPayment(id, command);
    }

    /** @param command the payer @return the payer */
    @PostMapping("/payer")
    @AiTool(kind = "write", confirm = true, summary = "Record who pays for a family")
    public ResponseEntity<PayerDto> createPayer(@Valid @RequestBody SavePayerCommand command) {
        PayerDto created = members.savePayer(command);
        return ResponseEntity.created(URI.create(ApiRoutes.MEMBER + "/admin/payer/" + created.id()))
                .body(created);
    }

    /** @return payers linked to a member the caller can reach */
    @GetMapping("/payer")
    @AiTool(kind = "read", summary = "List payers the caller can reach")
    public List<PayerDto> payers() {
        return members.payers(gymLocations.openToStaff());
    }
}
