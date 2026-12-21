package br.com.cliniccare.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final br.com.cliniccare.repository.AppUserRepository users;
    private final br.com.cliniccare.repository.TenantRepository tenants;
    private final br.com.cliniccare.service.PatientPortalMembershipAccess patientMemberships;
    public JwtAuthenticationFilter(JwtService jwtService,br.com.cliniccare.repository.AppUserRepository users,br.com.cliniccare.repository.TenantRepository tenants,br.com.cliniccare.service.PatientPortalMembershipAccess patientMemberships){this.jwtService=jwtService;this.users=users;this.tenants=tenants;this.patientMemberships=patientMemberships;}
    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
        String header=request.getHeader("Authorization");
        if(header!=null && header.startsWith("Bearer ")) {
            try {
                Claims claims=jwtService.parse(header.substring(7));
                if (!jwtService.belongsToCurrentInstance(claims)) throw new org.springframework.security.authentication.BadCredentialsException("A aplicação foi reiniciada. Entre novamente.");
                AuthPrincipal principal=jwtService.principal(claims);
                var current=users.findById(principal.userId()).filter(u -> u.isActive()
                    && java.util.Objects.equals(u.getRole(),principal.role()))
                    .orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException("Conta desativada ou alterada."));
                if (current.getPasswordChangedAt() != null) {
                    Number pwdAt = claims.get("pwd_at", Number.class);
                    if (pwdAt == null || pwdAt.longValue() < current.getPasswordChangedAt().toEpochMilli())
                        throw new org.springframework.security.authentication.BadCredentialsException("Senha alterada. Entre novamente.");
                }
                if (!current.isEmailVerified() && !"SUPER_ADMIN".equals(principal.role()))
                    throw new org.springframework.security.authentication.BadCredentialsException("Confirme seu e-mail para entrar.");
                Number av = claims.get("av", Number.class);
                if (av == null || av.longValue() != current.getAuthVersion())
                    throw new org.springframework.security.authentication.BadCredentialsException("Sessão revogada. Entre novamente.");
                if ("PATIENT".equals(principal.role())) {
                    if (!patientMemberships.isLinked(principal.userId(), principal.tenantId(), principal.patientId()))
                        throw new org.springframework.security.authentication.BadCredentialsException("Vínculo do paciente com a clínica não encontrado.");
                } else if (!java.util.Objects.equals(current.getTenantId(),principal.tenantId())
                    || !java.util.Objects.equals(current.getPatientId(),principal.patientId())) {
                    throw new org.springframework.security.authentication.BadCredentialsException("Conta desativada ou alterada.");
                }
                // Senha temporária: até trocar, só perfil próprio, me, logout e a troca.
                if (current.isMustChangePassword()) {
                    String path = request.getRequestURI();
                    boolean allowed = path.equals("/api/auth/change-password") || path.equals("/api/auth/me")
                        || path.equals("/api/auth/logout") || path.startsWith("/api/profile");
                    if (!allowed) throw new org.springframework.security.authentication.BadCredentialsException("Troca de senha obrigatória.");
                }
                if(principal.tenantId()!=null && tenants.findById(principal.tenantId()).filter(t -> "ACTIVE".equals(t.getStatus())).isEmpty())
                    throw new org.springframework.security.authentication.BadCredentialsException("Clínica suspensa.");
                var auth=new UsernamePasswordAuthenticationToken(principal,null,List.of(new SimpleGrantedAuthority("ROLE_"+principal.role())));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (Exception ignored) { SecurityContextHolder.clearContext(); }
        }
        chain.doFilter(request,response);
    }
}
