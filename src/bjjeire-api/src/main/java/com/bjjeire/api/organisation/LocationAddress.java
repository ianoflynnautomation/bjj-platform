package com.bjjeire.api.organisation;

/**
 * A gym's postal address. {@code country} is the ISO 3166-1 alpha-2 code the address is checked against: a code that is
 * not a country is refused, and the stored code is upper case.
 */
public record LocationAddress(String street, String postcode, String city, String region, String country) {}
