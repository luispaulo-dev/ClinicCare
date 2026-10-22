package br.com.cliniccare.domain;
import jakarta.persistence.*;
@Entity @Table(name="cost_centers")
public class CostCenter extends BaseTenantEntity {
 @Column(nullable=false) private String name; private String code; @Column(nullable=false) private boolean active=true;
 public String getName(){return name;} public void setName(String v){name=v;} public String getCode(){return code;} public void setCode(String v){code=v;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
