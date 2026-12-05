package com.bjjeire.api.organisation;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** What an owner sends to change the organisation's public details. The slug and payment mode stay as they are. */
public record UpdateOrganisationCommand(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 500) String logoUrl,
        @Size(max = 500) String faviconUrl,
        @NotBlank @Email String contactEmail,
        @NotNull Long version) {}
