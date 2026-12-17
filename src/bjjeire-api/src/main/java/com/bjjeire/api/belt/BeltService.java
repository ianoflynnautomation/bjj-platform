package com.bjjeire.api.belt;

import com.bjjeire.api.belt.BeltDtos.BeltSystemDto;
import com.bjjeire.api.belt.BeltDtos.CurriculumItemDto;
import com.bjjeire.api.belt.BeltDtos.ImportRankCommand;
import com.bjjeire.api.belt.BeltDtos.MemberBeltsDto;
import com.bjjeire.api.belt.BeltDtos.ProgressDto;
import com.bjjeire.api.belt.BeltDtos.PromotionDto;
import com.bjjeire.api.belt.BeltDtos.RankRequirementDto;
import com.bjjeire.api.belt.BeltDtos.ReadinessDto;
import com.bjjeire.api.belt.BeltDtos.RecordPromotionCommand;
import com.bjjeire.api.belt.BeltDtos.SaveBeltSystemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveCurriculumItemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveRankRequirementCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffDto;
import java.util.List;

/** Belt systems, readiness and promotions (spec 010 slice S4). */
public interface BeltService {
    /**
     * @param locationId when set, only the systems that location uses
     * @return every system; the adult and kids systems are written on the first read
     */
    List<BeltSystemDto> systems(String locationId);

    /** @return the new custom system */
    BeltSystemDto createSystem(SaveBeltSystemCommand command);

    /** @return the system after the edit. A stale version is 409; removing a rank a member holds is 409 */
    BeltSystemDto updateSystem(String id, SaveBeltSystemCommand command);

    /** @return the system's requirements, in rank order */
    List<RankRequirementDto> requirements(String beltSystemId);

    /** @return the requirement after it replaced any for the same step */
    RankRequirementDto saveRequirement(SaveRankRequirementCommand command);

    /** @return the system's curriculum */
    List<CurriculumItemDto> curriculum(String beltSystemId);

    /** @return the new curriculum technique */
    CurriculumItemDto addCurriculumItem(SaveCurriculumItemCommand command);

    /**
     * @param locationId the location whose members and systems are read; null for every location the caller reaches
     * @param beltSystemId when set, that system only
     * @return members ready for their next step, by name
     */
    List<ReadinessDto> readiness(String locationId, String beltSystemId);

    /** @return the promotion. A rank already held, or a lost race, is 409 {@code promotion-exists} */
    PromotionDto recordPromotion(RecordPromotionCommand command);

    /** @return the imported promotion. A member who already holds a rank in the system is 409 */
    PromotionDto importRank(ImportRankCommand command);

    /** @return the sign-off, and whether it was written now; a repeat returns the first */
    SignedOff signOff(SignOffCommand command);

    /** @return the member's ranks and history in the systems the location uses, or every reachable one */
    MemberBeltsDto memberBelts(String memberId, String locationId);

    /** @return the signed-in member's ranks, history and what is left; empty for an athlete with no member */
    List<ProgressDto> progress(String athleteId);

    /** Recomputes the stored readiness for every rank the member holds. Running twice changes nothing. */
    void refreshReadiness(String memberId);

    /** A sign-off, and whether this call wrote it. */
    record SignedOff(SignOffDto signOff, boolean created) {}
}
