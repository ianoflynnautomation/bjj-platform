package com.bjjeire.api.belt;

import com.bjjeire.api.belt.BeltDtos.BeltSystemDto;
import com.bjjeire.api.belt.BeltDtos.CurriculumItemDto;
import com.bjjeire.api.belt.BeltDtos.ImportRankCommand;
import com.bjjeire.api.belt.BeltDtos.MemberBeltsDto;
import com.bjjeire.api.belt.BeltDtos.PromotionDto;
import com.bjjeire.api.belt.BeltDtos.RankRequirementDto;
import com.bjjeire.api.belt.BeltDtos.ReadinessDto;
import com.bjjeire.api.belt.BeltDtos.RecordPromotionCommand;
import com.bjjeire.api.belt.BeltDtos.SaveBeltSystemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveCurriculumItemCommand;
import com.bjjeire.api.belt.BeltDtos.SaveRankRequirementCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffCommand;
import com.bjjeire.api.belt.BeltDtos.SignOffDto;
import com.bjjeire.api.common.AiTool;
import com.bjjeire.api.common.ApiRoutes;
import com.bjjeire.api.common.ValidObjectId;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Belt systems, requirements and the curriculum (owner), the readiness list and promotions (owner, manager, coach), and
 * a member's ranks (every staff role). Nothing here awards a promotion without a staff caller (umbrella FR-081).
 */
@RestController
@RequestMapping(ApiRoutes.BELT + "/admin")
@Profile("!seeder")
public class BeltAdminController {
    private final BeltService belts;

    /** @param belts belt tracking */
    public BeltAdminController(BeltService belts) {
        this.belts = belts;
    }

    /**
     * @param locationId when set, only the systems that location uses
     * @return the organisation's systems; the adult and kids systems are written on the first read
     */
    @GetMapping("/system")
    @AiTool(kind = "read", summary = "List the belt systems")
    public List<BeltSystemDto> systems(@RequestParam(required = false) @ValidObjectId String locationId) {
        return belts.systems(locationId);
    }

    /**
     * @param command the system's name, ranks and locations
     * @return 201 and the custom system
     */
    @PostMapping("/system")
    @AiTool(kind = "write", confirm = true, summary = "Add a belt system")
    public ResponseEntity<BeltSystemDto> createSystem(@Valid @RequestBody SaveBeltSystemCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED).body(belts.createSystem(command));
    }

    /**
     * @param id the system
     * @param command the full system and the version read; a stale version is 409
     * @return the system after the edit, which applies to future promotions
     */
    @PutMapping("/system/{id}")
    @AiTool(kind = "write", confirm = true, summary = "Edit a belt system's ranks or locations")
    public BeltSystemDto updateSystem(
            @PathVariable @ValidObjectId String id, @Valid @RequestBody SaveBeltSystemCommand command) {
        return belts.updateSystem(id, command);
    }

    /**
     * @param beltSystemId the system
     * @return its requirements, in rank order
     */
    @GetMapping("/requirement")
    @AiTool(kind = "read", summary = "List a belt system's requirements")
    public List<RankRequirementDto> requirements(@RequestParam @ValidObjectId String beltSystemId) {
        return belts.requirements(beltSystemId);
    }

    /**
     * @param command the step and what it needs
     * @return the requirement, replacing any for the same step
     */
    @PutMapping("/requirement")
    @AiTool(kind = "write", confirm = true, summary = "Set what a stripe or belt needs")
    public RankRequirementDto saveRequirement(@Valid @RequestBody SaveRankRequirementCommand command) {
        return belts.saveRequirement(command);
    }

    /**
     * @param beltSystemId the system
     * @return its curriculum, by name
     */
    @GetMapping("/curriculum")
    @AiTool(kind = "read", summary = "List a belt system's curriculum")
    public List<CurriculumItemDto> curriculum(@RequestParam @ValidObjectId String beltSystemId) {
        return belts.curriculum(beltSystemId);
    }

    /**
     * @param command the technique
     * @return 201 and the technique
     */
    @PostMapping("/curriculum")
    @AiTool(kind = "write", confirm = true, summary = "Add a curriculum technique")
    public ResponseEntity<CurriculumItemDto> addCurriculumItem(@Valid @RequestBody SaveCurriculumItemCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED).body(belts.addCurriculumItem(command));
    }

    /**
     * @param locationId the location; without it, every location the caller reaches where belt tracking is on
     * @param beltSystemId when set, that system only
     * @return members ready for their next stripe or belt, with what they met. A suggestion, never a promotion
     */
    @GetMapping("/readiness")
    @AiTool(kind = "read", summary = "List members ready for their next stripe or belt")
    public List<ReadinessDto> readiness(
            @RequestParam(required = false) @ValidObjectId String locationId,
            @RequestParam(required = false) @ValidObjectId String beltSystemId) {
        return belts.readiness(locationId, beltSystemId);
    }

    /**
     * @param command the member, the new rank and where it was awarded; {@code supersedes} for a correction
     * @return 201 and the promotion. A rank already held is 409 {@code urn:bjjeire:promotion-exists}
     */
    @PostMapping("/promotion")
    @AiTool(kind = "write", confirm = true, summary = "Record a promotion a coach has decided")
    public ResponseEntity<PromotionDto> recordPromotion(@Valid @RequestBody RecordPromotionCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED).body(belts.recordPromotion(command));
    }

    /**
     * @param command a rank brought from another system and its date
     * @return 201 and the imported promotion. A member who already holds a rank in the system is 409
     */
    @PostMapping("/rank")
    @AiTool(kind = "write", confirm = true, summary = "Record a rank brought from another system")
    public ResponseEntity<PromotionDto> importRank(@Valid @RequestBody ImportRankCommand command) {
        return ResponseEntity.status(HttpStatus.CREATED).body(belts.importRank(command));
    }

    /**
     * @param command the member and the technique
     * @return 201 and the sign-off, or 200 and the first one when it was already signed off
     */
    @PostMapping("/sign-off")
    @AiTool(kind = "write", confirm = true, summary = "Sign off a curriculum technique for a member")
    public ResponseEntity<SignOffDto> signOff(@Valid @RequestBody SignOffCommand command) {
        BeltService.SignedOff signedOff = belts.signOff(command);
        return ResponseEntity.status(signedOff.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(signedOff.signOff());
    }

    /**
     * @param id the member
     * @param locationId when set, only the systems that location uses
     * @return the member's ranks and promotion history
     */
    @GetMapping("/member/{id}")
    @AiTool(kind = "read", summary = "Show a member's ranks and promotions")
    public MemberBeltsDto member(
            @PathVariable @ValidObjectId String id, @RequestParam(required = false) @ValidObjectId String locationId) {
        return belts.memberBelts(id, locationId);
    }
}
