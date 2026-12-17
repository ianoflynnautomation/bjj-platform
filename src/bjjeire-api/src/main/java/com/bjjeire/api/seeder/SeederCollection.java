package com.bjjeire.api.seeder;

import com.bjjeire.api.account.Account;
import com.bjjeire.api.attendance.Attendance;
import com.bjjeire.api.attendance.CheckInPoint;
import com.bjjeire.api.belt.BeltSystem;
import com.bjjeire.api.belt.MemberRank;
import com.bjjeire.api.belt.Promotion;
import com.bjjeire.api.belt.RankRequirement;
import com.bjjeire.api.competition.Competition;
import com.bjjeire.api.feature.FeatureSetting;
import com.bjjeire.api.member.Member;
import com.bjjeire.api.member.Payer;
import com.bjjeire.api.membership.MembershipPlan;
import com.bjjeire.api.order.MerchOrder;
import com.bjjeire.api.organisation.OrganisationLocation;
import com.bjjeire.api.organisation.OrganisationSettings;
import com.bjjeire.api.product.Product;
import com.bjjeire.api.registration.CompetitionRegistration;
import com.bjjeire.api.staff.StaffLogin;
import com.bjjeire.api.timetable.TimetableClass;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * One seedable collection.
 *
 * @param testDatasetOnly true for a collection with no production seed. It is seeded, validated and pruned only when
 *     the test dataset is selected, so a production prune can never delete documents people created through the API
 * @param prunable false for a collection that acceptance runs also write through the API (sign-ups, competitor
 *     profiles): {@code --prune} leaves it alone, so seeding only adds or replaces its seeded documents
 */
public record SeederCollection(
        String name,
        String slug,
        Class<?> type,
        Function<Object, String> idOf,
        Consumer<Object> stampExpiry,
        boolean testDatasetOnly,
        boolean prunable) {
    public static final List<SeederCollection> ALL = List.of(
            new SeederCollection(
                    FeatureSetting.ENTITY_NAME,
                    "feature-settings",
                    FeatureSetting.class,
                    entity -> ((FeatureSetting) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    OrganisationSettings.ENTITY_NAME,
                    "organisation",
                    OrganisationSettings.class,
                    entity -> ((OrganisationSettings) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    OrganisationLocation.ENTITY_NAME,
                    "locations",
                    OrganisationLocation.class,
                    entity -> ((OrganisationLocation) entity).getId(),
                    entity -> {},
                    true,
                    true),
            // One login per role for acceptance's local sign-in (spec 007 slice 5, test dataset only). Never pruned:
            // invitations made through the API and the first owner the start-up move invited (#9132) must survive.
            new SeederCollection(
                    StaffLogin.ENTITY_NAME,
                    "staff-logins",
                    StaffLogin.class,
                    entity -> ((StaffLogin) entity).getId(),
                    entity -> {},
                    true,
                    false),
            new SeederCollection(
                    Competition.ENTITY_NAME,
                    "bjjeire-competitions",
                    Competition.class,
                    entity -> ((Competition) entity).getId(),
                    entity -> {},
                    true,
                    true),
            // BJJ Éire merch (test dataset only). Its photos are loaded from data-test/product-photos/ by SeederRunner.
            new SeederCollection(
                    Product.ENTITY_NAME,
                    "products",
                    Product.class,
                    entity -> ((Product) entity).getId(),
                    entity -> {},
                    true,
                    true),
            // A finished competition's medallists and one profile that owns medals (test dataset only, never pruned).
            new SeederCollection(
                    Account.ENTITY_NAME,
                    "accounts",
                    Account.class,
                    entity -> ((Account) entity).getId(),
                    entity -> {},
                    true,
                    false),
            // Orders the seeded accounts own or match (test dataset only, never pruned: acceptance runs place orders
            // through the API too). Their states are seeded directly, so acceptance needs no Stripe payment.
            new SeederCollection(
                    MerchOrder.ENTITY_NAME,
                    "orders",
                    MerchOrder.class,
                    entity -> ((MerchOrder) entity).getId(),
                    entity -> {},
                    true,
                    false),
            new SeederCollection(
                    CompetitionRegistration.ENTITY_NAME,
                    "bjjeire-competition-registrations",
                    CompetitionRegistration.class,
                    entity -> ((CompetitionRegistration) entity).getId(),
                    entity -> {},
                    true,
                    false),
            new SeederCollection(
                    Member.ENTITY_NAME,
                    "members",
                    Member.class,
                    entity -> ((Member) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    Payer.ENTITY_NAME,
                    "payers",
                    Payer.class,
                    entity -> ((Payer) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    MembershipPlan.ENTITY_NAME,
                    "membership-plans",
                    MembershipPlan.class,
                    entity -> ((MembershipPlan) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    TimetableClass.ENTITY_NAME,
                    "classes",
                    TimetableClass.class,
                    entity -> ((TimetableClass) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    Attendance.ENTITY_NAME,
                    "attendance",
                    Attendance.class,
                    entity -> ((Attendance) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    CheckInPoint.ENTITY_NAME,
                    "check-in-points",
                    CheckInPoint.class,
                    entity -> ((CheckInPoint) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    BeltSystem.ENTITY_NAME,
                    "belt-systems",
                    BeltSystem.class,
                    entity -> ((BeltSystem) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    RankRequirement.ENTITY_NAME,
                    "rank-requirements",
                    RankRequirement.class,
                    entity -> ((RankRequirement) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    MemberRank.ENTITY_NAME,
                    "member-ranks",
                    MemberRank.class,
                    entity -> ((MemberRank) entity).getId(),
                    entity -> {},
                    true,
                    true),
            new SeederCollection(
                    Promotion.ENTITY_NAME,
                    "promotions",
                    Promotion.class,
                    entity -> ((Promotion) entity).getId(),
                    entity -> {},
                    true,
                    true));
}
