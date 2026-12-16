package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="refresh_tokens")
public class RefreshToken {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id",nullable=false) private UUID userId;
 @Column(name="tenant_id") private UUID tenantId;
 @Column(name="patient_id") private UUID patientId;
 @Column(name="token_hash",nullable=false,unique=true) private String tokenHash;
 @Column(name="expires_at",nullable=false) private Instant expiresAt;
 @Column(name="revoked_at") private Instant revokedAt;
 @Column(name="created_at") private Instant createdAt=Instant.now();
 @Column(name="family_started_at") private Instant familyStartedAt;
 public Instant getCreatedAt(){return createdAt;}
 public Instant getFamilyStartedAt(){return familyStartedAt;} public void setFamilyStartedAt(Instant v){familyStartedAt=v;}
 public UUID getId(){return id;} public UUID getUserId(){return userId;} public void setUserId(UUID v){userId=v;} public UUID getTenantId(){return tenantId;} public void setTenantId(UUID v){tenantId=v;} public UUID getPatientId(){return patientId;} public void setPatientId(UUID v){patientId=v;} public String getTokenHash(){return tokenHash;} public void setTokenHash(String v){tokenHash=v;}
 public Instant getExpiresAt(){return expiresAt;} public void setExpiresAt(Instant v){expiresAt=v;} public Instant getRevokedAt(){return revokedAt;} public void setRevokedAt(Instant v){revokedAt=v;}
}
