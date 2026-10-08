package br.com.cliniccare.domain;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="tenants")
public class Tenant {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(nullable=false) private String name;
    @Column(nullable=false, unique=true) private String slug;
    @Column(name="document_number") private String documentNumber;
    @Column(nullable=false) private String email;
    private String phone;
    @Column(nullable=false) private String status="ACTIVE";
    @Column(name="operating_mode", nullable=false) private String operatingMode="TEAM";
    @Column(name="created_at") private Instant createdAt=Instant.now();
    @Column(name="updated_at") private Instant updatedAt=Instant.now();
    public UUID getId(){return id;} public String getName(){return name;} public void setName(String v){name=v;}
    public String getSlug(){return slug;} public void setSlug(String v){slug=v;} public String getDocumentNumber(){return documentNumber;} public void setDocumentNumber(String v){documentNumber=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;} public String getPhone(){return phone;} public void setPhone(String v){phone=v;}
    public String getStatus(){return status;} public void setStatus(String v){status=v;}
    public String getOperatingMode(){return operatingMode;} public void setOperatingMode(String v){operatingMode=v==null?"TEAM":v.trim().toUpperCase(java.util.Locale.ROOT);}
    public boolean isSoloMode(){return "SOLO".equals(operatingMode);}
}
