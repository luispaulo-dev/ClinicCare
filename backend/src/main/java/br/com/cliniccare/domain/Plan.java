package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import com.fasterxml.jackson.databind.JsonNode;

@Entity @Table(name="plans")
public class Plan {
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @Column(nullable=false, unique=true) private String code;
 @Column(nullable=false) private String name;
 private String description;
 @Column(name="monthly_price", nullable=false) private BigDecimal monthlyPrice;
 @Column(name="max_users", nullable=false) private Integer maxUsers;
 @Column(name="max_patients", nullable=false) private Integer maxPatients;
 @Column(name="max_professionals", nullable=false) private Integer maxProfessionals;
 @Column(name="annual_price") private BigDecimal annualPrice;
 @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition="jsonb", nullable=false) private JsonNode features;
 private boolean active=true;
 public UUID getId(){return id;} public String getCode(){return code;} public String getName(){return name;} public String getDescription(){return description;}
 public BigDecimal getMonthlyPrice(){return monthlyPrice;} public BigDecimal getAnnualPrice(){return annualPrice;} public Integer getMaxUsers(){return maxUsers;} public Integer getMaxPatients(){return maxPatients;} public Integer getMaxProfessionals(){return maxProfessionals;} public JsonNode getFeatures(){return features;} public boolean isActive(){return active;}
}
