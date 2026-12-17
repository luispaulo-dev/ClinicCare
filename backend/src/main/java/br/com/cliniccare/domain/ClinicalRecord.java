package br.com.cliniccare.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode; import org.hibernate.type.SqlTypes; import com.fasterxml.jackson.databind.JsonNode;
@Entity @Table(name="clinical_records")
public class ClinicalRecord extends BaseTenantEntity {
 @Version @Column(nullable=false) private Long version; public Long getVersion(){return version;}
 @Column(name="patient_id",nullable=false) private UUID patientId; @Column(name="appointment_id") private UUID appointmentId; @Column(name="author_id",nullable=false) private UUID authorId;
 @Column(name="specialty_code") private String specialtyCode; @Column(name="template_code") private String templateCode; @Column(nullable=false) private String title;
 @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition="jsonb",nullable=false) private JsonNode content;
 @Column(name="record_type",nullable=false) private String recordType="EVOLUTION"; @Column(nullable=false) private String status="DRAFT";
 @Column(name="signed_at") private Instant signedAt; @Column(name="signed_by") private UUID signedBy; @Column(name="signature_hash") private String signatureHash;
 public UUID getPatientId(){return patientId;} public void setPatientId(UUID v){patientId=v;} public UUID getAppointmentId(){return appointmentId;} public void setAppointmentId(UUID v){appointmentId=v;} public UUID getAuthorId(){return authorId;} public void setAuthorId(UUID v){authorId=v;}
 public String getSpecialtyCode(){return specialtyCode;} public void setSpecialtyCode(String v){specialtyCode=v;} public String getTemplateCode(){return templateCode;} public void setTemplateCode(String v){templateCode=v;} public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public JsonNode getContent(){return content;} public void setContent(JsonNode v){content=v;} public String getRecordType(){return recordType;} public void setRecordType(String v){recordType=v;} public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public Instant getSignedAt(){return signedAt;} public void setSignedAt(Instant v){signedAt=v;} public UUID getSignedBy(){return signedBy;} public void setSignedBy(UUID v){signedBy=v;} public String getSignatureHash(){return signatureHash;} public void setSignatureHash(String v){signatureHash=v;}
}
