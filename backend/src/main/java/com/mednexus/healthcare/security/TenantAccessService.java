package com.mednexus.healthcare.security;

import com.mednexus.healthcare.common.ForbiddenException;
import com.mednexus.healthcare.platform.AuditService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class TenantAccessService {

    private final AuditService auditService;

    public TenantAccessService(AuditService auditService) {
        this.auditService = auditService;
    }

    public UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ForbiddenException("Authentication required");
        }
        return principal;
    }

    public UUID requireCurrentHospitalId() {
        UserPrincipal principal = currentUser();
        if (principal.getHospitalId() == null) {
            throw new ForbiddenException("Hospital tenant context is required for this operation");
        }
        return principal.getHospitalId();
    }

    public void assertHospitalAccess(UUID targetHospitalId) {
        UserPrincipal principal = currentUser();
        if (principal.hasRole("SUPER_ADMIN")) {
            return;
        }
        if (principal.getHospitalId() == null || !principal.getHospitalId().equals(targetHospitalId)) {
            auditService.log(targetHospitalId, "TENANT_ISOLATION_VIOLATION", "HOSPITAL",
                    String.valueOf(targetHospitalId), "DENIED",
                    "User attempted cross-hospital access from hospital " + principal.getHospitalId());
            throw new ForbiddenException("Cross-hospital access is forbidden");
        }
    }

    public void assertStrictlyHospitalStaff(UUID targetHospitalId) {
        UserPrincipal principal = currentUser();
        if (principal.getHospitalId() == null || !principal.getHospitalId().equals(targetHospitalId)) {
            auditService.log(targetHospitalId, "TENANT_ISOLATION_VIOLATION", "HOSPITAL",
                    String.valueOf(targetHospitalId), "DENIED",
                    "Strict hospital tenant check failed");
            throw new ForbiddenException("Access denied: resource belongs to another hospital");
        }
    }
}
