package com.bjjeire.api.audit;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class AuditRecorder {
    private final AuditLogRepository auditLogRepository;
    private final AuditInfoProvider auditInfoProvider;
    private final Counter auditFailures;

    public AuditRecorder(
            AuditLogRepository auditLogRepository, AuditInfoProvider auditInfoProvider, MeterRegistry meterRegistry) {
        this.auditLogRepository = auditLogRepository;
        this.auditInfoProvider = auditInfoProvider;
        this.auditFailures = Counter.builder("audit.record.failures")
                .description("Audit log writes that were swallowed after the repository threw")
                .register(meterRegistry);
    }

    public void record(AuditAction action, String entityType, String entityId, long affectedCount) {
        record(action, entityType, entityId, null, affectedCount);
    }

    public void record(
            AuditAction action, String entityType, String entityId, List<String> entityIds, long affectedCount) {
        recordAs(auditInfoProvider.currentUser(), action, entityType, entityId, entityIds, affectedCount);
    }

    /**
     * Records an action under a named actor instead of the caller's identity: for work about a person whose identifier
     * must not be kept, such as an account deletion (FR-026), or done by no caller at all.
     *
     * @param actor who acted, for example {@code SELF} or {@code INACTIVITY}
     */
    public void recordAs(
            String actor,
            AuditAction action,
            String entityType,
            String entityId,
            List<String> entityIds,
            long affectedCount) {
        try {
            auditLogRepository.save(AuditLogEntry.builder()
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .entityIds(entityIds)
                    .affectedCount(affectedCount)
                    .actor(actor)
                    .correlationId(auditInfoProvider.correlationId())
                    .staffLoginId(auditInfoProvider.staffLoginId())
                    .supportGrantId(auditInfoProvider.supportGrantId())
                    .timestampUtc(auditInfoProvider.currentInstant())
                    .build());
        } catch (RuntimeException exception) {
            auditFailures.increment();
            log.warn(
                    "Audit record failed for action {} on {} (affected {})",
                    action,
                    entityType,
                    affectedCount,
                    exception);
        }
    }
}
