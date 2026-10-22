package br.com.cliniccare.repository;
import br.com.cliniccare.domain.FinancialEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface FinancialEntryRepository extends JpaRepository<FinancialEntry, UUID> { List<FinancialEntry> findAllByTenantIdOrderByDueDateDesc(UUID tenantId); List<FinancialEntry> findAllByTenantIdAndEntryType(UUID tenantId, String entryType); Optional<FinancialEntry> findByIdAndTenantId(UUID id, UUID tenantId); }
