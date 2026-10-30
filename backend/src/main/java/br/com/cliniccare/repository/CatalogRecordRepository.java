package br.com.cliniccare.repository;
import br.com.cliniccare.domain.CatalogRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface CatalogRecordRepository extends JpaRepository<CatalogRecord, UUID> { List<CatalogRecord> findAllByTenantIdAndCategoryOrderByNameAsc(UUID tenantId, String category); Optional<CatalogRecord> findByIdAndTenantId(UUID id, UUID tenantId); }
