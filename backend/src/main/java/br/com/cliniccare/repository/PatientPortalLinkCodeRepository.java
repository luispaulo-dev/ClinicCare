package br.com.cliniccare.repository;

import br.com.cliniccare.domain.PatientPortalLinkCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PatientPortalLinkCodeRepository extends JpaRepository<PatientPortalLinkCode, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PatientPortalLinkCode> findByTokenHashAndUsedAtIsNullAndRevokedAtIsNull(String tokenHash);
    List<PatientPortalLinkCode> findAllByTenantIdAndPatientIdAndUsedAtIsNullAndRevokedAtIsNull(UUID tenantId, UUID patientId);
}
