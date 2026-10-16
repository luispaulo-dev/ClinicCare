package br.com.cliniccare.domain;
import jakarta.persistence.*;
import java.time.Instant;
import java.math.BigDecimal;
import java.util.UUID;
@Entity @Table(name="appointments")
public class Appointment extends BaseTenantEntity {
 @Column(name="patient_id",nullable=false) private UUID patientId; @Column(name="therapist_id",nullable=false) private UUID therapistId; @Column(name="unit_id") private UUID unitId;
 private String room; @Column(name="specialty_code") private String specialtyCode; @Column(nullable=false) private String title; private String description;
 @Column(name="starts_at",nullable=false) private Instant startsAt; @Column(name="ends_at",nullable=false) private Instant endsAt;
 @Column(nullable=false) private String status="SCHEDULED"; @Column(name="recurrence_group") private UUID recurrenceGroup; @Column(name="recurrence_rule") private String recurrenceRule;
 private BigDecimal price; @Column(name="created_by") private UUID createdBy;
 public UUID getPatientId(){return patientId;} public void setPatientId(UUID v){patientId=v;} public UUID getTherapistId(){return therapistId;} public void setTherapistId(UUID v){therapistId=v;} public UUID getUnitId(){return unitId;} public void setUnitId(UUID v){unitId=v;}
 public String getRoom(){return room;} public void setRoom(String v){room=v;} public String getSpecialtyCode(){return specialtyCode;} public void setSpecialtyCode(String v){specialtyCode=v;} public String getTitle(){return title;} public void setTitle(String v){title=v;}
 public String getDescription(){return description;} public void setDescription(String v){description=v;} public Instant getStartsAt(){return startsAt;} public void setStartsAt(Instant v){startsAt=v;} public Instant getEndsAt(){return endsAt;} public void setEndsAt(Instant v){endsAt=v;}
 public String getStatus(){return status;} public void setStatus(String v){status=v;} public UUID getRecurrenceGroup(){return recurrenceGroup;} public void setRecurrenceGroup(UUID v){recurrenceGroup=v;} public String getRecurrenceRule(){return recurrenceRule;} public void setRecurrenceRule(String v){recurrenceRule=v;}
 public BigDecimal getPrice(){return price;} public void setPrice(BigDecimal v){price=v;} public UUID getCreatedBy(){return createdBy;} public void setCreatedBy(UUID v){createdBy=v;}
}
