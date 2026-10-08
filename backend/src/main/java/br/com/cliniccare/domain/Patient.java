package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.time.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.databind.JsonNode;

@Entity @Table(name="patients")
public class Patient extends BaseTenantEntity {
 @Column(name="full_name",nullable=false) private String fullName;
 @Column(name="social_name") private String socialName;
 private String email; private String phone;
 @Column(name="birth_date") private LocalDate birthDate;
 @Column(name="document_number") private String documentNumber;
 private String gender;
 @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition="jsonb",nullable=false) private JsonNode address;
 @JdbcTypeCode(SqlTypes.JSON) @Column(name="emergency_contact",columnDefinition="jsonb",nullable=false) private JsonNode emergencyContact;
 private String notes;
 @Column(nullable=false) private String status="ACTIVE";
 @Column(name="lgpd_consent",nullable=false) private boolean lgpdConsent;
 @Column(name="consent_at") private Instant consentAt;
 @Column(name="guardian_name") private String guardianName;
 @Column(name="guardian_document") private String guardianDocument;
 public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;} public String getSocialName(){return socialName;} public void setSocialName(String v){socialName=v;}
 public String getEmail(){return email;} public void setEmail(String v){email=v;} public String getPhone(){return phone;} public void setPhone(String v){phone=v;} public LocalDate getBirthDate(){return birthDate;} public void setBirthDate(LocalDate v){birthDate=v;}
 public String getDocumentNumber(){return documentNumber;} public void setDocumentNumber(String v){documentNumber=v;} public String getGender(){return gender;} public void setGender(String v){gender=v;}
 public JsonNode getAddress(){return address;} public void setAddress(JsonNode v){address=v;} public JsonNode getEmergencyContact(){return emergencyContact;} public void setEmergencyContact(JsonNode v){emergencyContact=v;}
 public String getNotes(){return notes;} public void setNotes(String v){notes=v;} public String getStatus(){return status;} public void setStatus(String v){status=v;}
 public boolean isLgpdConsent(){return lgpdConsent;} public void setLgpdConsent(boolean v){lgpdConsent=v;} public Instant getConsentAt(){return consentAt;} public void setConsentAt(Instant v){consentAt=v;}
 public String getGuardianName(){return guardianName;} public void setGuardianName(String v){guardianName=v;} public String getGuardianDocument(){return guardianDocument;} public void setGuardianDocument(String v){guardianDocument=v;}
}
