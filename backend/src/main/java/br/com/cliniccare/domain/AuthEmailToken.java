package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/** Token de confirmação de e-mail / reset de senha. Só o hash fica no banco. */
@Entity @Table(name="auth_email_tokens")
public class AuthEmailToken {
 public static final String EMAIL_CONFIRMATION="EMAIL_CONFIRMATION";
 public static final String PASSWORD_RESET="PASSWORD_RESET";
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="user_id",nullable=false) private UUID userId;
 @Column(nullable=false,length=30) private String purpose;
 @Column(name="token_hash",nullable=false,unique=true,length=64) private String tokenHash;
 @Column(name="expires_at",nullable=false) private Instant expiresAt;
 @Column(name="used_at") private Instant usedAt;
 @Column(name="revoked_at") private Instant revokedAt;
 @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
 public UUID getId(){return id;}
 public UUID getUserId(){return userId;} public void setUserId(UUID v){userId=v;}
 public String getPurpose(){return purpose;} public void setPurpose(String v){purpose=v;}
 public String getTokenHash(){return tokenHash;} public void setTokenHash(String v){tokenHash=v;}
 public Instant getExpiresAt(){return expiresAt;} public void setExpiresAt(Instant v){expiresAt=v;}
 public Instant getUsedAt(){return usedAt;} public void setUsedAt(Instant v){usedAt=v;}
 public Instant getRevokedAt(){return revokedAt;} public void setRevokedAt(Instant v){revokedAt=v;}
 public Instant getCreatedAt(){return createdAt;}
}
