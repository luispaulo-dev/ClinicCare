package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Subscription;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> { Optional<Subscription> findFirstByTenantIdOrderByCreatedAtDesc(UUID tenantId); List<Subscription> findAllByStatusIn(Collection<String> statuses); }
