package br.com.cliniccare.controller;
import br.com.cliniccare.dto.AuthDtos.*; import br.com.cliniccare.security.AuthPrincipal; import br.com.cliniccare.security.JwtService; import br.com.cliniccare.service.AuthService; import br.com.cliniccare.tenant.TenantAccess;
import jakarta.validation.Valid; import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*; import java.util.Map;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final AuthService service; private final JwtService jwt; public AuthController(AuthService service, JwtService jwt){this.service=service;this.jwt=jwt;}
 @GetMapping("/instance") public Map<String,String> instance(){return Map.of("instanceId",jwt.instanceId());}
 @GetMapping("/clinics") public java.util.List<PublicClinic> clinics(){return service.publicClinics();}
 @GetMapping("/invitations/{token}") public InvitationPreview invitation(@PathVariable String token){return service.previewInvitation(token);}
 @PostMapping("/register") public RegisterResponse register(@Valid @RequestBody RegisterRequest req){return service.register(req);}
 @PostMapping("/login") public AuthResponse login(@Valid @RequestBody LoginRequest req,jakarta.servlet.http.HttpServletRequest request){// Não confiar em X-Real-IP/X-Forwarded-For sem proxy confiável configurado: o cliente poderia rotacionar o header e zerar o rate limit.
  return service.login(req,request.getRemoteAddr());}
 @PostMapping("/refresh") public AuthResponse refresh(@Valid @RequestBody RefreshRequest req){return service.refresh(req);}
 @PostMapping("/logout") public ResponseEntity<?> logout(@RequestBody(required=false) RefreshRequest req){service.logout(req==null?null:req.refreshToken());return ResponseEntity.ok(Map.of("mensagem","Sessão encerrada."));}
 @GetMapping("/me") public AuthPrincipal me(){return TenantAccess.principal();}
 public record PasswordChange(String currentPassword,String newPassword){}
 @PostMapping("/change-password") @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()") public ResponseEntity<?> changePassword(@RequestBody PasswordChange request){service.changePassword(TenantAccess.userId(),request.currentPassword(),request.newPassword());return ResponseEntity.ok(Map.of("mensagem","Senha alterada. Entre novamente com a nova senha."));}
}
