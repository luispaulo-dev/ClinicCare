package br.com.cliniccare.domain;
import jakarta.persistence.*; import java.time.Instant; import java.util.UUID;
@Entity @Table(name="notifications")
public class Notification extends BaseTenantEntity {
 @Column(name="user_id") private UUID userId; @Column(nullable=false) private String channel="IN_APP"; @Column(nullable=false) private String title; @Column(nullable=false,columnDefinition="text") private String message;
 @Column(name="notification_type") private String notificationType; @Column(name="read_at") private Instant readAt; @Column(name="scheduled_for") private Instant scheduledFor; @Column(name="sent_at") private Instant sentAt;
 public UUID getUserId(){return userId;} public void setUserId(UUID v){userId=v;} public String getChannel(){return channel;} public void setChannel(String v){channel=v;} public String getTitle(){return title;} public void setTitle(String v){title=v;} public String getMessage(){return message;} public void setMessage(String v){message=v;}
 public String getNotificationType(){return notificationType;} public void setNotificationType(String v){notificationType=v;} public Instant getReadAt(){return readAt;} public void setReadAt(Instant v){readAt=v;} public Instant getScheduledFor(){return scheduledFor;} public void setScheduledFor(Instant v){scheduledFor=v;} public Instant getSentAt(){return sentAt;} public void setSentAt(Instant v){sentAt=v;}
}
