package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface UnitRepository extends JpaRepository<Unit, UUID> { List<Unit> findAllByTenantIdOrderByNameAsc(UUID tenantId); Optional<Unit> findByIdAndTenantId(UUID id, UUID tenantId); }
