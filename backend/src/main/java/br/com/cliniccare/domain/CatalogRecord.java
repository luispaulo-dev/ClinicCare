package br.com.cliniccare.domain;
import jakarta.persistence.*; import org.hibernate.annotations.JdbcTypeCode; import org.hibernate.type.SqlTypes; import com.fasterxml.jackson.databind.JsonNode;
@Entity @Table(name="catalog_records")
public class CatalogRecord extends BaseTenantEntity {
 @Column(nullable=false) private String category; @Column(nullable=false) private String name; @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition="jsonb",nullable=false) private JsonNode payload;
 @Column(nullable=false) private boolean active=true;
 public String getCategory(){return category;} public void setCategory(String v){category=v;} public String getName(){return name;} public void setName(String v){name=v;} public JsonNode getPayload(){return payload;} public void setPayload(JsonNode v){payload=v;} public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
}
