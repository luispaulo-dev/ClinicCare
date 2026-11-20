package br.com.cliniccare.repository;

import br.com.cliniccare.domain.PatientPortalMembership;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface PatientPortalMembershipRepository extends JpaRepository<PatientPortalMembership, UUID> {
    List<PatientPortalMembership> findAllByUserIdOrderByCreatedAtAsc(UUID userId);
    Optional<PatientPortalMembership> findByTenantIdAndUserId(UUID tenantId, UUID userId);
    Optional<PatientPortalMembership> findByTenantIdAndPatientId(UUID tenantId, UUID patientId);
    boolean existsByTenantIdAndUserIdAndPatientId(UUID tenantId, UUID userId, UUID patientId);
    boolean existsByUserId(UUID userId);
    void deleteByTenantIdAndPatientId(UUID tenantId, UUID patientId);
}
