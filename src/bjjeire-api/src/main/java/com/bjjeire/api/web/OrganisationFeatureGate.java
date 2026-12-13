package com.bjjeire.api.web;

import java.util.List;

/**
 * One organisation feature's routes and the sentence a switched-off caller sees.
 *
 * @param flag the flag that has to be on somewhere
 * @param prefixes path prefixes, matched as a whole segment
 * @param detail problem detail while the feature is off everywhere
 */
public record OrganisationFeatureGate(FeatureFlag flag, List<String> prefixes, String detail) {}
