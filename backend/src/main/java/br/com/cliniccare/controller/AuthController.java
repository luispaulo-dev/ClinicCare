package br.com.cliniccare.controller;
import br.com.cliniccare.config.RefreshCookie;
import br.com.cliniccare.dto.AuthDtos.*; import br.com.cliniccare.security.AuthPrincipal; import br.com.cliniccare.security.JwtService; import br.com.cliniccare.service.AuthService; import br.com.cliniccare.tenant.TenantAccess;
import jakarta.servlet.http.HttpServletRequest; import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid; import org.springframework.http.HttpStatus; import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*; import org.springframework.web.server.ResponseStatusException; import java.util.Map;
@RestController @RequestMapping("/api/auth")
public class AuthController {
 private final AuthService service; private final JwtService jwt; public AuthController(AuthService service, JwtService jwt){this.service=service;this.jwt=jwt;}
 @GetMapping("/instance") public Map<String,String> instance(){return Map.of("instanceId",jwt.instanceId());}
 @GetMapping("/clinics") public java.util.List<PublicClinic> clinics(){return service.publicClinics();}
 @GetMapping("/invitations/{token}") public InvitationPreview invitation(@PathVariable String token){return service.previewInvitation(token);}
 @PostMapping("/register") public RegisterResponse register(@Valid @RequestBody RegisterRequest req,HttpServletRequest request,HttpServletResponse response){
  RegisterResponse result=service.register(req,request.getRemoteAddr());
  return new RegisterResponse(result.status(),result.message(),RefreshCookie.set(request,response,result.auth()));
 }
 @PostMapping("/login") public AuthResponse login(@Valid @RequestBody LoginRequest req,HttpServletRequest request,HttpServletResponse response){
  // IP vem de getRemoteAddr(); atrás do nginx, o RemoteIpValve só confia em
  // X-Forwarded-For de proxy interno e o nginx sobrescreve o header com o IP real.
  return RefreshCookie.set(request,response,service.login(req,request.getRemoteAddr()));
 }
 @PostMapping("/refresh") public AuthResponse refresh(@RequestBody(required=false) RefreshRequest req,HttpServletRequest request,HttpServletResponse response){
  String cookie=RefreshCookie.read(request);
  String raw=cookie!=null&&!cookie.isBlank()?cookie:(req==null?null:req.refreshToken());
  if(raw==null||raw.isBlank())throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Sessão expirada. Entre novamente.");
  // Cookie é credencial ambiente: exigir header customizado (anti-CSRF, além de SameSite=Strict).
  if(cookie!=null&&!cookie.isBlank()&&request.getHeader("X-ClinicCare-Client")==null)
   throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Requisição inválida.");
  return RefreshCookie.set(request,response,service.refresh(new RefreshRequest(raw)));
 }
 @PostMapping("/logout") public ResponseEntity<?> logout(@RequestBody(required=false) RefreshRequest req,HttpServletRequest request,HttpServletResponse response){
  String cookie=RefreshCookie.read(request);
  service.logout(cookie!=null&&!cookie.isBlank()?cookie:(req==null?null:req.refreshToken()));
  RefreshCookie.clear(request,response);
  return ResponseEntity.ok(Map.of("mensagem","Sessão encerrada."));
 }
 @PostMapping("/confirm-email") public ResponseEntity<?> confirmEmail(@Valid @RequestBody ConfirmEmailRequest req,HttpServletRequest request){
  service.confirmEmail(req.token(),request.getRemoteAddr());
  return ResponseEntity.ok(Map.of("mensagem","E-mail confirmado. Agora é só entrar com sua senha."));
 }
 @PostMapping("/resend-confirmation") public ResponseEntity<?> resendConfirmation(@Valid @RequestBody EmailRequest req,HttpServletRequest request){
  return ResponseEntity.ok(Map.of("mensagem",service.resendConfirmation(req.email(),request.getRemoteAddr())));
 }
 @GetMapping("/me") public AuthPrincipal me(){return TenantAccess.principal();}
 public record PasswordChange(String currentPassword,String newPassword){}
 @PostMapping("/change-password") @org.springframework.security.access.prepost.PreAuthorize("isAuthenticated()") public ResponseEntity<?> changePassword(@RequestBody PasswordChange request){service.changePassword(TenantAccess.userId(),request.currentPassword(),request.newPassword());return ResponseEntity.ok(Map.of("mensagem","Senha alterada. Entre novamente com a nova senha."));}
}
