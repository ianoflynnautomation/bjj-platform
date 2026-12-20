package com.bjjeire.api.memberapp;

/**
 * One organisation an athlete belongs to. This API does not store the index (ADR-0023): the control plane does, and
 * this process only adds itself.
 *
 * @param id the organisation slug
 * @param name the name the phone shows
 * @param url the origin of that organisation's app
 * @param logoUrl the logo, or blank
 */
public record AthleteOrganisation(String id, String name, String url, String logoUrl) {}
