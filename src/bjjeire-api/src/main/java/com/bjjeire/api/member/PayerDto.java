package com.bjjeire.api.member;

import java.util.List;

/** A payer as the API returns it. */
public record PayerDto(String id, String memberId, String name, String email, List<String> memberIds, Long version) {}
