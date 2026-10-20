package br.com.cliniccare.repository;
import br.com.cliniccare.domain.ClinicalRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface ClinicalRecordRepository extends JpaRepository<ClinicalRecord, UUID> { List<ClinicalRecord> findAllByTenantIdAndPatientIdOrderByCreatedAtDesc(UUID tenantId, UUID patientId); Optional<ClinicalRecord> findByIdAndTenantId(UUID id, UUID tenantId); }
