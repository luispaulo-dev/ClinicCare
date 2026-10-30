package br.com.cliniccare.repository;
import br.com.cliniccare.domain.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;
public interface NotificationRepository extends JpaRepository<Notification, UUID> { List<Notification> findAllByTenantIdAndUserIdOrderByCreatedAtDesc(UUID tenantId, UUID userId); List<Notification> findAllByTenantIdOrderByCreatedAtDesc(UUID tenantId); boolean existsByTenantIdAndNotificationTypeAndTitleAndCreatedAtAfter(UUID tenantId,String type,String title,java.time.Instant after); boolean existsByTenantIdAndUserIdAndNotificationTypeAndTitleAndCreatedAtAfter(UUID tenantId,UUID userId,String type,String title,java.time.Instant after); }
