package br.com.cliniccare.domain;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

@Entity @Table(name="app_users")
public class AppUser {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(name="tenant_id") private UUID tenantId;
 @Column(name="patient_id") private UUID patientId;
 @Column(name="full_name", nullable=false) private String fullName;
 @Column(nullable=false, unique=true) private String email;
 @Column(name="password_hash", nullable=false) private String passwordHash;
 @Column(nullable=false) private String role;
 @Column(name="specialty_code") private String specialtyCode;
 @Column(name="employment_type",nullable=false) private String employmentType="SERVICE_PROVIDER";
 @Column(name="monthly_salary",precision=12,scale=2) private java.math.BigDecimal monthlySalary;
 @Column(name="hourly_rate",precision=12,scale=2) private java.math.BigDecimal hourlyRate;
 @Column(name="payroll_absence_policy",nullable=false) private String payrollAbsencePolicy="INTEGRAL";
 @Column(name="clt_absence_count",nullable=false) private Integer cltAbsenceCount=0;
 @Column(name="clt_absence_month") private String cltAbsenceMonth=YearMonth.now(ZoneId.of("America/Sao_Paulo")).toString();
 @Column(name="work_days") private String workDays="MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY";
 @Column(name="work_start_time") private LocalTime workStartTime;
 @Column(name="work_end_time") private LocalTime workEndTime;
 @Column(nullable=false) private boolean active=true;
 @Column(name="must_change_password", nullable=false) private boolean mustChangePassword=false;
 @Column(name="last_login_at") private Instant lastLoginAt;
 @Column(name="email_verified_at") private Instant emailVerifiedAt;
 @Column(name="password_changed_at") private Instant passwordChangedAt;
 @Column(name="auth_version", nullable=false) private long authVersion=0;
 public long getAuthVersion(){return authVersion;} public void setAuthVersion(long v){authVersion=v;}
 public void bumpAuthVersion(){authVersion++;}
 @Column(name="profile_photo_path") private String profilePhotoPath;
 @Column(name="profile_photo_content_type") private String profilePhotoContentType;
 @Column(name="created_at") private Instant createdAt=Instant.now();
 @Column(name="updated_at") private Instant updatedAt=Instant.now();
 public UUID getId(){return id;} public UUID getTenantId(){return tenantId;} public void setTenantId(UUID v){tenantId=v;}
 public UUID getPatientId(){return patientId;} public void setPatientId(UUID v){patientId=v;}
 public String getFullName(){return fullName;} public void setFullName(String v){fullName=v;} public String getEmail(){return email;} public void setEmail(String v){email=v;}
 @JsonIgnore public String getPasswordHash(){return passwordHash;} public void setPasswordHash(String v){passwordHash=v;} public String getRole(){return role;} public void setRole(String v){role=v;}
 public String getSpecialtyCode(){return specialtyCode;} public void setSpecialtyCode(String v){specialtyCode=v;} public String getEmploymentType(){return employmentType;} public void setEmploymentType(String v){employmentType=v;} public java.math.BigDecimal getMonthlySalary(){return monthlySalary;} public void setMonthlySalary(java.math.BigDecimal v){monthlySalary=v;} public java.math.BigDecimal getHourlyRate(){return hourlyRate;} public void setHourlyRate(java.math.BigDecimal v){hourlyRate=v;} public String getPayrollAbsencePolicy(){return payrollAbsencePolicy;} public void setPayrollAbsencePolicy(String v){payrollAbsencePolicy=v;}
 public Integer getCltAbsenceCount(){return cltAbsenceCount;} public void setCltAbsenceCount(Integer v){cltAbsenceCount=v;}
 public String getCltAbsenceMonth(){return cltAbsenceMonth;} public void setCltAbsenceMonth(String v){cltAbsenceMonth=v;}
 public String getWorkDays(){return workDays;} public void setWorkDays(String v){workDays=v;}
 public LocalTime getWorkStartTime(){return workStartTime;} public void setWorkStartTime(LocalTime v){workStartTime=v;}
 public LocalTime getWorkEndTime(){return workEndTime;} public void setWorkEndTime(LocalTime v){workEndTime=v;}
 public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
 public Instant getLastLoginAt(){return lastLoginAt;} public void setLastLoginAt(Instant v){lastLoginAt=v;} public Instant getEmailVerifiedAt(){return emailVerifiedAt;} public void setEmailVerifiedAt(Instant v){emailVerifiedAt=v;}
 public boolean isEmailVerified(){return emailVerifiedAt!=null;} public boolean isMustChangePassword(){return mustChangePassword;} public void setMustChangePassword(boolean v){mustChangePassword=v;}
 public Instant getPasswordChangedAt(){return passwordChangedAt;} public void setPasswordChangedAt(Instant v){passwordChangedAt=v;}
 @JsonIgnore public String getProfilePhotoPath(){return profilePhotoPath;} public void setProfilePhotoPath(String v){profilePhotoPath=v;} @JsonIgnore public String getProfilePhotoContentType(){return profilePhotoContentType;} public void setProfilePhotoContentType(String v){profilePhotoContentType=v;}
}
