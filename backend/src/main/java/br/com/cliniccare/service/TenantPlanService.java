package br.com.cliniccare.service;

import br.com.cliniccare.domain.Plan;
import br.com.cliniccare.domain.Subscription;
import br.com.cliniccare.repository.PlanRepository;
import br.com.cliniccare.repository.SubscriptionRepository;
import br.com.cliniccare.tenant.TenantAccess;
import br.com.cliniccare.tenant.TenantScope;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

/** Regras centrais de plano aplicadas no servidor (não dependem apenas da interface). */
@Service
public class TenantPlanService {
    private final SubscriptionRepository subscriptions;
    private final PlanRepository plans;
    private final TenantScope tenantScope;

    public TenantPlanService(SubscriptionRepository subscriptions, PlanRepository plans, TenantScope tenantScope) {
        this.subscriptions = subscriptions;
        this.plans = plans;
        this.tenantScope = tenantScope;
    }

    @Transactional(readOnly = true)
    public Plan currentPlan() {
        UUID tenantId = TenantAccess.tenantId();
        tenantScope.activate(tenantId);
        Subscription subscription = subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenantId)
            .orElseThrow(() -> new IllegalStateException("A clínica não possui uma assinatura configurada."));
        return plans.findById(subscription.getPlanId())
            .orElseThrow(() -> new IllegalStateException("O plano da clínica não foi encontrado."));
    }

    @Transactional(readOnly = true)
    public boolean hasFeature(String feature) {
        UUID tenantId = TenantAccess.tenantId();
        tenantScope.activate(tenantId);
        Subscription subscription = subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenantId).orElse(null);
        if (!subscriptionAllowsFeatures(subscription)) return false;
        JsonNode features = currentPlan().getFeatures();
        return features != null && features.path(feature).asBoolean(false);
    }

    @Transactional(readOnly = true)
    public void requireFeature(String feature, String displayName) {
        if (!hasFeature(feature)) {
            throw new AccessDeniedException("O recurso '" + displayName + "' não está disponível no plano atual. Faça upgrade para habilitá-lo.");
        }
    }

    @Transactional(readOnly = true)
    public boolean hasFeatureForTenant(UUID tenantId, String feature) {
        tenantScope.activate(tenantId);
        Subscription subscription = subscriptions.findFirstByTenantIdOrderByCreatedAtDesc(tenantId).orElse(null);
        if (!subscriptionAllowsFeatures(subscription)) return false;
        Plan plan = plans.findById(subscription.getPlanId()).orElse(null);
        JsonNode features = plan == null ? null : plan.getFeatures();
        return features != null && features.path(feature).asBoolean(false);
    }

    /** Dias de carência após o vencimento antes de cortar os recursos do plano. */
    static final int GRACE_DAYS = 3;

    private boolean subscriptionAllowsFeatures(Subscription subscription) {
        return subscriptionAllowsFeatures(subscription, java.time.LocalDate.now());
    }

    static boolean subscriptionAllowsFeatures(Subscription subscription, java.time.LocalDate today) {
        if (subscription == null || subscription.getStatus() == null) return false;
        switch (subscription.getStatus()) {
            case "TRIAL" -> {
                java.time.LocalDate trialEnd = subscription.getTrialEndsAt() != null
                    ? subscription.getTrialEndsAt() : subscription.getDueDate();
                return trialEnd != null && !trialEnd.isBefore(today); // fail-closed
            }
            case "ACTIVE", "PAST_DUE", "CANCEL_REQUESTED" -> {
                // Vencido além da carência curta não libera recursos, mesmo se o
                // status ainda estiver ACTIVE (inadimplência sem baixa do gateway).
                java.time.LocalDate due = subscription.getDueDate();
                return due != null && !due.plusDays(GRACE_DAYS).isBefore(today); // fail-closed
            }
            default -> {
                return false; // CANCELED, EXPIRED, SUSPENDED e status desconhecidos
            }
        }
    }
}
