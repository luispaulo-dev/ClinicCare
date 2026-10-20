package br.com.cliniccare.repository;
import br.com.cliniccare.domain.ClinicalAttachment; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ClinicalAttachmentRepository extends JpaRepository<ClinicalAttachment,UUID> { List<ClinicalAttachment> findAllByTenantIdAndClinicalRecordIdOrderByCreatedAtDesc(UUID tenantId,UUID recordId); Optional<ClinicalAttachment> findByIdAndTenantId(UUID id,UUID tenantId); }
