package br.com.cliniccare.repository;
import br.com.cliniccare.domain.CostCenter; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface CostCenterRepository extends JpaRepository<CostCenter,UUID>{List<CostCenter> findAllByTenantIdOrderByNameAsc(UUID tenantId);Optional<CostCenter> findByIdAndTenantId(UUID id,UUID tenantId);}
