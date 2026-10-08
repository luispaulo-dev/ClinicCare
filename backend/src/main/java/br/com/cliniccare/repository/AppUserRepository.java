package br.com.cliniccare.repository;
import br.com.cliniccare.domain.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface AppUserRepository extends JpaRepository<AppUser, UUID> { Optional<AppUser> findByEmailIgnoreCase(String email); List<AppUser> findAllByTenantIdOrderByFullNameAsc(UUID tenantId); long countByTenantIdAndActiveTrue(UUID tenantId); long countByTenantIdAndActiveTrueAndRoleNot(UUID tenantId, String role); Optional<AppUser> findByPatientIdAndTenantId(UUID patientId,UUID tenantId); Optional<AppUser> findByIdAndTenantId(UUID id,UUID tenantId); }
