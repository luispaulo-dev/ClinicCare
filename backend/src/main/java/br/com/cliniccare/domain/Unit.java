package br.com.cliniccare.domain;
import jakarta.persistence.*;
@Entity @Table(name="units")
public class Unit extends BaseTenantEntity {
 @Column(nullable=false) private String name; private String address; private String phone; @Column(nullable=false) private boolean active=true;
 public String getName(){return name;} public void setName(String v){name=v;} public String getAddress(){return address;} public void setAddress(String v){address=v;} public String getPhone(){return phone;} public void setPhone(String v){phone=v;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
