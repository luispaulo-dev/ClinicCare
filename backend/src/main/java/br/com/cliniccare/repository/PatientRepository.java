package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Patient;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface PatientRepository extends JpaRepository<Patient, UUID> { List<Patient> findAllByTenantIdOrderByFullNameAsc(UUID tenantId); long countByTenantIdAndStatus(UUID tenantId, String status); Optional<Patient> findByIdAndTenantId(UUID id, UUID tenantId); Optional<Patient> findByTenantIdAndEmailIgnoreCase(UUID tenantId, String email); }
