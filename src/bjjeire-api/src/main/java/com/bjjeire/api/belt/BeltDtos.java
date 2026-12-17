package com.bjjeire.api.belt;

import com.bjjeire.api.belt.Readiness.Check;
import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Belt systems, requirements, promotions and progress on the wire. */
public final class BeltDtos {
    private BeltDtos() {}

    /**
     * One rank in a system.
     *
     * @param key lower-case letters, digits and {@code -}; unique in the system
     * @param colour {@code #RRGGBB}
     * @param stripes 0 to 4
     * @param order lower comes first; unique in the system
     */
    public record BeltRankDto(
            @NotBlank @Pattern(regexp = "^[a-z0-9-]{1,40}$") String key,
            @NotBlank @Size(max = 60) String name,
            @NotBlank @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String colour,
            @Min(0) @Max(4) int stripes,
            @Min(0) @Max(1000) int order) {}

    /**
     * A belt system.
     *
     * @param kind {@code adult}, {@code kids} or {@code custom}
     * @param locationIds locations that use it
     */
    public record BeltSystemDto(
            String id, String name, String kind, List<BeltRankDto> ranks, List<String> locationIds, long version) {}

    /**
     * Adds or replaces a system. {@code version} is required on a replacement.
     *
     * @param ranks 1 to 30
     */
    public record SaveBeltSystemCommand(
            @NotBlank @Size(max = 80) String name,
            @NotEmpty @Size(max = 30) List<@Valid @NotNull BeltRankDto> ranks,
            List<@ValidObjectId String> locationIds,
            Long version) {}

    /**
     * What one step needs. An unset number asks for nothing.
     *
     * @param fromRank the step's start, worked out from the system; null for the first rank with no stripes
     */
    public record RankRequirementDto(
            String id,
            String beltSystemId,
            String fromRank,
            Integer fromStripes,
            String toRank,
            int toStripes,
            Integer minClasses,
            Integer minWeeksAtRank,
            Integer minAge,
            List<String> curriculumItemIds) {}

    /** Sets the requirement for the step to {@code toRank} and {@code toStripes}, replacing one already set. */
    public record SaveRankRequirementCommand(
            @NotNull @ValidObjectId String beltSystemId,
            @NotBlank String toRank,
            @Min(0) @Max(4) int toStripes,
            @Min(0) @Max(10000) Integer minClasses,
            @Min(0) @Max(1000) Integer minWeeksAtRank,
            @Min(0) @Max(120) Integer minAge,
            List<@ValidObjectId String> curriculumItemIds) {}

    /** A curriculum technique. {@code link} is an optional https video link. */
    public record CurriculumItemDto(String id, String beltSystemId, String name, String link) {}

    /** Adds a curriculum technique. */
    public record SaveCurriculumItemCommand(
            @NotNull @ValidObjectId String beltSystemId,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 500) String link) {}

    /** A rank and stripes, with the rank's name and colour. */
    public record StepDto(String rank, String rankName, String colour, int stripes) {}

    /**
     * One member against the requirement for their next step.
     *
     * @param locationId where a promotion from this row is recorded: the first location in scope that uses the system
     *     and is the member's home or where they trained
     * @param since the date of the last promotion
     * @param next null at the top of the system
     */
    public record ReadinessDto(
            String memberId,
            String memberName,
            String beltSystemId,
            String beltSystemName,
            String locationId,
            String rank,
            String rankName,
            int stripes,
            LocalDate since,
            StepDto next,
            boolean ready,
            List<Check> met,
            List<Check> missing) {}

    /**
     * Records a promotion. {@code on} defaults to today at the location and cannot be in the future.
     *
     * @param supersedes the member's latest promotion in this system, when this one corrects it
     */
    public record RecordPromotionCommand(
            @NotNull @ValidObjectId String memberId,
            @NotNull @ValidObjectId String beltSystemId,
            @NotBlank String toRank,
            @Min(0) @Max(4) int toStripes,
            @NotNull @ValidObjectId String locationId,
            LocalDate on,
            @ValidObjectId String supersedes) {}

    /** A rank brought from another system, with the date it was awarded (FR-034). */
    public record ImportRankCommand(
            @NotNull @ValidObjectId String memberId,
            @NotNull @ValidObjectId String beltSystemId,
            @NotBlank String rank,
            @Min(0) @Max(4) int stripes,
            @NotNull LocalDate on) {}

    /**
     * One promotion.
     *
     * @param byName the recording staff member's name, when the login still exists
     * @param source {@code coach} or {@code import}
     */
    public record PromotionDto(
            String id,
            String memberId,
            String beltSystemId,
            String fromRank,
            Integer fromStripes,
            String toRank,
            String toRankName,
            int toStripes,
            LocalDate on,
            String byStaffId,
            String byName,
            String locationId,
            String supersedes,
            String source) {}

    /** Signs a curriculum technique off for a member. {@code on} defaults to today. */
    public record SignOffCommand(
            @NotNull @ValidObjectId String memberId,
            @NotNull @ValidObjectId String curriculumItemId,
            LocalDate on) {}

    /** One sign-off. */
    public record SignOffDto(String id, String memberId, String curriculumItemId, String byStaffId, LocalDate on) {}

    /** A rank a member holds. */
    public record HeldRankDto(
            String beltSystemId,
            String beltSystemName,
            String rank,
            String rankName,
            String colour,
            int stripes,
            LocalDate since) {}

    /**
     * A member's ranks and history, in the systems the location uses.
     *
     * @param promotions every promotion no later one supersedes, newest first
     */
    public record MemberBeltsDto(String memberId, List<HeldRankDto> ranks, List<PromotionDto> promotions) {}

    /**
     * The signed-in member's progress in one system.
     *
     * @param next null at the top of the system
     * @param requirementsSet false when the next step has no requirement
     * @param history every promotion no later one supersedes, newest first
     */
    public record ProgressDto(
            String beltSystemId,
            String beltSystemName,
            String rank,
            String rankName,
            String colour,
            int stripes,
            LocalDate since,
            StepDto next,
            boolean requirementsSet,
            boolean ready,
            List<Check> met,
            List<Check> missing,
            List<PromotionDto> history) {}
}
