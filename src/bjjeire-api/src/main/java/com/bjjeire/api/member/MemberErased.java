package com.bjjeire.api.member;

/** A member was erased. The id is the whole event (ADR-0017). */
public record MemberErased(String memberId) {}
