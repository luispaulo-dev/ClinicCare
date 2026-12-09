package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.time.*;
import java.util.UUID;

@Entity @Table(name="subscriptions")
public class Subscription extends BaseTenantEntity {
 @Column(name="plan_id", nullable=false) private UUID planId;
 @Column(nullable=false) private String status="TRIAL";
 @Column(name="started_at", nullable=false) private LocalDate startedAt=LocalDate.now();
 @Column(name="due_date", nullable=false) private LocalDate dueDate=LocalDate.now().plusDays(14);
 @Column(name="trial_ends_at") private LocalDate trialEndsAt;
 @Column(name="canceled_at") private Instant canceledAt;
 @Column(name="billing_reference") private String billingReference;
 public UUID getPlanId(){return planId;} public void setPlanId(UUID v){planId=v;} public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public LocalDate getStartedAt(){return startedAt;} public LocalDate getDueDate(){return dueDate;} public void setDueDate(LocalDate v){dueDate=v;} public LocalDate getTrialEndsAt(){return trialEndsAt;} public void setTrialEndsAt(LocalDate v){trialEndsAt=v;}
 public Instant getCanceledAt(){return canceledAt;} public void setCanceledAt(Instant v){canceledAt=v;}
}
