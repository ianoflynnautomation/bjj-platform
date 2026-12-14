package com.bjjeire.api.member;

import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.constraints.NotBlank;
import java.util.List;

/** What staff send to record who pays for a family. */
public record SavePayerCommand(
        @ValidObjectId String memberId,
        @NotBlank String name,
        String email,
        List<@ValidObjectId String> memberIds,
        Long version) {}
