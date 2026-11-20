package br.com.cliniccare.service;

import br.com.cliniccare.repository.PatientPortalMembershipRepository;
import br.com.cliniccare.tenant.TenantScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

/** Valida o vínculo contextual do paciente antes de aceitar um JWT de outra clínica. */
@Service
public class PatientPortalMembershipAccess {
    private final PatientPortalMembershipRepository memberships;
    private final TenantScope scope;

    public PatientPortalMembershipAccess(PatientPortalMembershipRepository memberships, TenantScope scope) {
        this.memberships = memberships;
        this.scope = scope;
    }

    @Transactional(readOnly = true)
    public boolean isLinked(UUID userId, UUID tenantId, UUID patientId) {
        if (userId == null || tenantId == null || patientId == null) return false;
        scope.activateForUser(tenantId, userId);
        return memberships.existsByTenantIdAndUserIdAndPatientId(tenantId, userId, patientId);
    }
}
