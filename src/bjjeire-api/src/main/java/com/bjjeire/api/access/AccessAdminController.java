package com.bjjeire.api.access;

import com.bjjeire.api.access.AccessDtos.AccessEventDto;
import com.bjjeire.api.access.AccessDtos.AccessSettingsDto;
import com.bjjeire.api.access.AccessDtos.UpdateAccessSettingsCommand;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The access log and the owner's entry policy. */
@RestController
@RequestMapping(ApiRoutes.ACCESS + "/admin")
public class AccessAdminController {
    private final AccessService access;

    /** @param access the log and the policy */
    public AccessAdminController(AccessService access) {
        this.access = access;
    }

    /**
     * @param locationId optional location
     * @param page 1-based
     * @param pageSize falls back to 20 outside 1–100
     * @return attempts, newest first
     */
    @GetMapping("/log")
    @AiTool(kind = "read", summary = "List entries and refusals, newest first")
    public PagedResponse<AccessEventDto> log(
            @RequestParam(required = false) String locationId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) int pageSize) {
        return access.log(new PaginationRequest(page, pageSize), locationId);
    }

    /** @return the entry policy, or the defaults when none has been saved */
    @GetMapping("/settings")
    @AiTool(kind = "read", summary = "Read whether entries count as attendance, and the past-due rule")
    public AccessSettingsDto settings() {
        return access.settings();
    }

    /**
     * @param command the replacement policy
     * @return the saved policy
     */
    @PutMapping("/settings")
    @AiTool(
            kind = "write",
            confirm = true,
            summary = "Choose whether entries count as attendance, and the past-due rule")
    public AccessSettingsDto update(@Valid @RequestBody UpdateAccessSettingsCommand command) {
        return access.update(command);
    }
}
