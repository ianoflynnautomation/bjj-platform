package com.bjjeire.api.audit;

public enum AuditAction {
    Delete,
    DeleteMany,
    Clear,
    UpdateMany,
    Create,
    Update,
    Publish,
    /** An account was deleted; the actor is who deleted it: SELF, ORGANISER or INACTIVITY (FR-026). */
    AccountDeleted,
    /** A deleted account's orders were released: the account id, the order ids and their count (FR-026). */
    AccountOrdersReleased,
    /** An inactive account was warned it will be deleted (FR-031). */
    AccountInactivityWarned,
    /** An account holder downloaded their data; the actor is SELF and the entity the account id (FR-026). */
    AccountDataExported,
    /** One request an operator made under a support grant: entity type is the method and path (FR-006, #9106). */
    SupportRequest,
    /** An owner changed a feature switch. The entity id is the feature's wire name (spec 010 FR-006). */
    FeatureSwitched,
    /** A member's personal details were blanked and the id kept (spec 010 slice S2). */
    MemberErased,
    /** Staff recorded a hand payment (spec 010 slice S2, #9210). */
    PaymentRecorded
}
