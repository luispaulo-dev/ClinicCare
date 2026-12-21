package br.com.cliniccare.dto;
import jakarta.validation.constraints.*;
public final class AuthDtos {
 private AuthDtos(){}
 public record RegisterRequest(
     @Size(max=180) String clinicName,
     @NotBlank @Size(max=180) String fullName,
     @Email @NotBlank @Size(max=180) String email,
     @NotBlank @Size(min=12,max=72) String password,
     @Size(max=30) String phone,
     String accountType,
     String clinicSlug,
     String employeeRole,
     @Size(max=128) String invitationToken,
     @Size(max=128) String portalLinkCode,
     String operatingMode,
     @Size(max=30) String specialtyCode,
     String workDays,
     java.time.LocalTime workStartTime,
     java.time.LocalTime workEndTime,
     Boolean termsAccepted
 ){}
 public record LoginRequest(@Email @NotBlank String email,@NotBlank String password){}
 public record EmailRequest(@Email @NotBlank @Size(max=180) String email){}
 public record ConfirmEmailRequest(@NotBlank @Size(max=256) String token){}
 public record RefreshRequest(@Size(max=256) String refreshToken){} // opcional: cookie HttpOnly é a via principal
 public record AuthResponse(String accessToken,String refreshToken,UserView user,String clinicName,boolean mustChangePassword){
  public AuthResponse(String accessToken,String refreshToken,UserView user,String clinicName){this(accessToken,refreshToken,user,clinicName,false);}
 }
 public record RegisterResponse(String status,String message,AuthResponse auth){}
 public record PublicClinic(String name,String slug){}
 public record InvitationPreview(String clinicName,String role,java.time.Instant expiresAt){}
 public record UserView(String id,String fullName,String email,String role,String tenantId,String patientId,String employmentType){}
}
