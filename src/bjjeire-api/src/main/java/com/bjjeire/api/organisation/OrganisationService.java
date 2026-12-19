package com.bjjeire.api.organisation;

import com.bjjeire.api.common.PagedResponse;
import com.bjjeire.api.common.PaginationRequest;
import com.bjjeire.api.organisation.LocationCommands.CloseLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.CreateLocationCommand;
import com.bjjeire.api.organisation.LocationCommands.UpdateLocationCommand;
import com.bjjeire.api.organisation.OrganisationDtos.LocationDto;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationAdminDto;
import com.bjjeire.api.organisation.OrganisationDtos.OrganisationPublicDto;
import java.util.Optional;

/** The organisation's settings and its gyms. */
public interface OrganisationService {
    Optional<OrganisationPublicDto> getPublic();

    Optional<OrganisationAdminDto> getAdmin();

    Optional<OrganisationAdminDto> update(UpdateOrganisationCommand command);

    /** Sets the financial year end the revenue forecast runs to (spec 010 slice S11). */
    Optional<OrganisationAdminDto> updateFinancialYearEnd(FinancialYearEndCommand command);

    PagedResponse<LocationDto> listLocations(PaginationRequest pagination, String basePath);

    LocationDto createLocation(CreateLocationCommand command);

    Optional<LocationDto> updateLocation(String id, UpdateLocationCommand command);

    Optional<LocationDto> closeLocation(String id, CloseLocationCommand command);
}
