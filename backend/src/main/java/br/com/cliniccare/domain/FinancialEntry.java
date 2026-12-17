package br.com.cliniccare.domain;
import jakarta.persistence.*;
import java.math.BigDecimal; import java.time.LocalDate; import java.util.UUID;
@Entity @Table(name="financial_entries")
public class FinancialEntry extends BaseTenantEntity {
 @Version @Column(nullable=false) private Long version; public Long getVersion(){return version;}
 @Column(name="entry_type",nullable=false) private String entryType; @Column(nullable=false) private String description; private String category;
 @Column(nullable=false) private BigDecimal amount; @Column(name="due_date",nullable=false) private LocalDate dueDate; @Column(name="paid_at") private LocalDate paidAt;
 @Column(nullable=false) private String status="PENDING"; @Column(name="patient_id") private UUID patientId; @Column(name="cost_center_id") private UUID costCenterId; @Column(name="employee_id") private UUID employeeId;
 @Column(name="payment_method") private String paymentMethod; private String notes; @Column(name="created_by") private UUID createdBy;
 public String getEntryType(){return entryType;} public void setEntryType(String v){entryType=v;} public String getDescription(){return description;} public void setDescription(String v){description=v;} public String getCategory(){return category;} public void setCategory(String v){category=v;}
 public BigDecimal getAmount(){return amount;} public void setAmount(BigDecimal v){amount=v;} public LocalDate getDueDate(){return dueDate;} public void setDueDate(LocalDate v){dueDate=v;} public LocalDate getPaidAt(){return paidAt;} public void setPaidAt(LocalDate v){paidAt=v;}
 public String getStatus(){return status;} public void setStatus(String v){status=v;} public UUID getPatientId(){return patientId;} public void setPatientId(UUID v){patientId=v;} public UUID getCostCenterId(){return costCenterId;} public void setCostCenterId(UUID v){costCenterId=v;} public UUID getEmployeeId(){return employeeId;} public void setEmployeeId(UUID v){employeeId=v;}
 public String getPaymentMethod(){return paymentMethod;} public void setPaymentMethod(String v){paymentMethod=v;} public String getNotes(){return notes;} public void setNotes(String v){notes=v;} public UUID getCreatedBy(){return createdBy;} public void setCreatedBy(UUID v){createdBy=v;}
}
