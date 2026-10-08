package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface TenantRepository extends JpaRepository<Tenant, UUID> { Optional<Tenant> findBySlug(String slug); }
