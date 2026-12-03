package com.bjjeire.api.account;

import java.util.ArrayList;
import java.util.List;

/** The feature sections of one data export, filled by the {@link AccountDataContributor}s. */
public final class AccountDataSections {
    private final List<AccountDataExportDto.ExportedSignUpDto> signUps = new ArrayList<>();
    private final List<AccountDataExportDto.ExportedOrderDto> orders = new ArrayList<>();

    AccountDataSections() {}

    /**
     * Adds competition sign-ups.
     *
     * @param signUps newest first
     */
    public void addSignUps(List<AccountDataExportDto.ExportedSignUpDto> signUps) {
        this.signUps.addAll(signUps);
    }

    /**
     * Adds merch orders.
     *
     * @param orders newest first
     */
    public void addOrders(List<AccountDataExportDto.ExportedOrderDto> orders) {
        this.orders.addAll(orders);
    }

    List<AccountDataExportDto.ExportedSignUpDto> signUps() {
        return List.copyOf(signUps);
    }

    List<AccountDataExportDto.ExportedOrderDto> orders() {
        return List.copyOf(orders);
    }
}
