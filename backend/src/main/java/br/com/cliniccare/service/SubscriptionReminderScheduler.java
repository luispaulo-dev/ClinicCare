package br.com.cliniccare.service;

import br.com.cliniccare.domain.*; import br.com.cliniccare.repository.*; import br.com.cliniccare.tenant.TenantScope;
import org.springframework.scheduling.annotation.Scheduled; import org.springframework.stereotype.Component; import org.springframework.transaction.annotation.Transactional;
import java.time.*; import java.time.temporal.ChronoUnit; import java.util.*;

@Component
public class SubscriptionReminderScheduler {
 private static final Set<Long> REMINDER_DAYS=Set.of(10L,5L,3L,0L);
 private final TenantRepository tenants;private final SubscriptionRepository subscriptions;private final AppUserRepository users;private final NotificationRepository notifications;private final TenantScope scope;
 public SubscriptionReminderScheduler(TenantRepository t,SubscriptionRepository s,AppUserRepository u,NotificationRepository n,TenantScope sc){tenants=t;subscriptions=s;users=u;notifications=n;scope=sc;}
 @Scheduled(cron="0 0 8 * * *",zone="America/Sao_Paulo") @Transactional public void sendDueDateReminders(){LocalDate today=LocalDate.now(ZoneId.of("America/Sao_Paulo"));for(Tenant tenant:tenants.findAll()){scope.activate(tenant.getId());Subscription sub=subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenant.getId()).orElse(null);if(sub==null||!Set.of("TRIAL","ACTIVE").contains(sub.getStatus()))continue;long days=ChronoUnit.DAYS.between(today,sub.getDueDate());if(!REMINDER_DAYS.contains(days))continue;List<AppUser> owners=users.findAllByTenantIdOrderByFullNameAsc(tenant.getId()).stream().filter(u->Set.of("CLINIC_OWNER","CLINIC_ADMIN").contains(u.getRole())&&u.isActive()).toList();String label=days==0?"vence hoje":("vence em "+days+" dias");String title="Sua assinatura "+label;Instant start=today.atStartOfDay(ZoneId.of("America/Sao_Paulo")).toInstant();for(AppUser owner:owners){scope.activateForUser(tenant.getId(),owner.getId());if(notifications.existsByTenantIdAndUserIdAndNotificationTypeAndTitleAndCreatedAtAfter(tenant.getId(),owner.getId(),"SUBSCRIPTION_DUE",title,start))continue;Notification n=new Notification();n.setTenantId(tenant.getId());n.setUserId(owner.getId());n.setTitle(title);n.setMessage("A assinatura da clínica vence em "+sub.getDueDate()+". Acesse a área de assinatura para simular o pagamento ou atualizar a cobrança.");n.setNotificationType("SUBSCRIPTION_DUE");n.setChannel("IN_APP");n.setScheduledFor(start);n.setSentAt(Instant.now());notifications.save(n);}}}
}
