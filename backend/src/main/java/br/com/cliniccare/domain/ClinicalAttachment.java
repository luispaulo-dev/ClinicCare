package br.com.cliniccare.domain;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="clinical_attachments")
public class ClinicalAttachment {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id",nullable=false) private UUID tenantId;
 @Column(name="clinical_record_id",nullable=false) private UUID clinicalRecordId;
 @Column(name="original_name",nullable=false) private String originalName;
 @Column(name="stored_name",nullable=false) private String storedName;
 @Column(name="content_type") private String contentType;
 @Column(name="size_bytes",nullable=false) private long sizeBytes;
 @Column(name="storage_path",nullable=false) private String storagePath;
 @Column(name="uploaded_by",nullable=false) private UUID uploadedBy;
 @Column(name="created_at",nullable=false) private Instant createdAt=Instant.now();
 public UUID getId(){return id;} public UUID getTenantId(){return tenantId;} public void setTenantId(UUID v){tenantId=v;} public UUID getClinicalRecordId(){return clinicalRecordId;} public void setClinicalRecordId(UUID v){clinicalRecordId=v;}
 public String getOriginalName(){return originalName;} public void setOriginalName(String v){originalName=v;} public String getStoredName(){return storedName;} public void setStoredName(String v){storedName=v;} public String getContentType(){return contentType;} public void setContentType(String v){contentType=v;}
 public long getSizeBytes(){return sizeBytes;} public void setSizeBytes(long v){sizeBytes=v;} public String getStoragePath(){return storagePath;} public void setStoragePath(String v){storagePath=v;} public UUID getUploadedBy(){return uploadedBy;} public void setUploadedBy(UUID v){uploadedBy=v;} public Instant getCreatedAt(){return createdAt;}
}
