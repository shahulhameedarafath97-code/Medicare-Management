package com.mednexus.healthcare.platform;

import com.mednexus.healthcare.security.UserPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuditService {

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public void log(UUID hospitalId, String action, String resourceType, String resourceId, String outcome, String details) {
        AuditLog entry = new AuditLog();
        entry.setHospitalId(hospitalId);
        entry.setAction(action);
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setOutcome(outcome);
        entry.setDetails(details);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            entry.setActorUserId(principal.getUserId());
            entry.setActorEmail(principal.getEmail());
            entry.setActorRole(String.join(",", principal.getRoles()));
            if (entry.getHospitalId() == null) {
                entry.setHospitalId(principal.getHospitalId());
            }
        }
        auditLogRepository.save(entry);
    }

    public void logExplicitActor(UUID hospitalId, UUID actorUserId, String actorEmail, String actorRole,
                                 String action, String resourceType, String resourceId, String outcome,
                                 String details, String ipAddress) {
        AuditLog entry = new AuditLog();
        entry.setHospitalId(hospitalId);
        entry.setActorUserId(actorUserId);
        entry.setActorEmail(actorEmail);
        entry.setActorRole(actorRole);
        entry.setAction(action);
        entry.setResourceType(resourceType);
        entry.setResourceId(resourceId);
        entry.setOutcome(outcome);
        entry.setDetails(details);
        entry.setIpAddress(ipAddress);
        auditLogRepository.save(entry);
    }
}
