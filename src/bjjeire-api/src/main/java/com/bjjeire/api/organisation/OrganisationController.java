package com.bjjeire.api.organisation;

import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationPublicDto;
import com.bjjeire.api.web.ApiProblems;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The public face of the organisation this API serves. The admin routes live on {@link OrganisationAdminController}.
 */
@Tag(name = "Organisation")
@RestController
@RequiredArgsConstructor
@RequestMapping(ApiRoutes.ORGANISATION)
public class OrganisationController {
    private final OrganisationService organisationService;

    @GetMapping
    @Operation(summary = "The organisation's public name, logo and the currency of its default location")
    public ResponseEntity<OrganisationPublicDto> getOrganisation() {
        return organisationService.getPublic().map(ResponseEntity::ok).orElseThrow(ApiProblems::notFound);
    }
}
