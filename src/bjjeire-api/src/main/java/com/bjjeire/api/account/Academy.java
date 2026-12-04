package com.bjjeire.api.account;

/**
 * The academy a competitor represents: a name they typed (spec 006, #9013). An academy picked from the retired Irish
 * directory may still hold a {@code gymId} in the stored document; it is history only, never read or returned (#9012).
 *
 * @param name display name
 */
public record Academy(String name) {}
