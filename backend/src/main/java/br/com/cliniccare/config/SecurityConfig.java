package br.com.cliniccare.config;

import br.com.cliniccare.security.JwtAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.*;
import java.util.List;

@Configuration @EnableMethodSecurity
public class SecurityConfig {
 @Bean PasswordEncoder passwordEncoder(){return new BCryptPasswordEncoder(12);}
 @Bean SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwt, @Qualifier("corsConfigurationSource") CorsConfigurationSource cors) throws Exception {
  return http.csrf(c->c.disable()).cors(c->c.configurationSource(cors)).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
   .headers(h->{
    h.contentTypeOptions(c->{});
    h.frameOptions(f->f.deny());
    h.referrerPolicy(r->r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER));
    h.permissionsPolicy(p->p.policy("camera=(), microphone=(), geolocation=(), payment=()"));
    h.contentSecurityPolicy(c->c.policyDirectives("default-src 'none'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"));
    h.httpStrictTransportSecurity(s->s.includeSubDomains(true).maxAgeInSeconds(31536000));
   })
   .exceptionHandling(e->e.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
   .authorizeHttpRequests(a->a.requestMatchers("/api/auth/**","/actuator/health","/actuator/health/**").permitAll()
    .requestMatchers("/v3/api-docs/**","/swagger-ui/**","/swagger-ui.html").hasRole("SUPER_ADMIN")
    .requestMatchers(HttpMethod.OPTIONS,"/**").permitAll().anyRequest().authenticated())
   .addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class).httpBasic(h->h.disable()).formLogin(f->f.disable()).build();
 }
 @Bean CorsConfigurationSource corsConfigurationSource(@Value("${app.frontend-url}") String frontendUrl){
  // Somente a origem configurada por ambiente; sem localhost fixo em produção.
  // (Swagger/OpenAPI só respondem se SPRINGDOC_ENABLED=true; padrão desligado.)
  CorsConfiguration cfg=new CorsConfiguration(); cfg.setAllowedOrigins(List.of(frontendUrl.trim()));
  cfg.setAllowedMethods(List.of("GET","POST","PUT","PATCH","DELETE","OPTIONS")); cfg.setAllowedHeaders(List.of("Authorization","Content-Type","Accept","X-ClinicCare-Client")); cfg.setAllowCredentials(true); // cookie HttpOnly de refresh exige credenciais, só na origem configurada
  UrlBasedCorsConfigurationSource source=new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/**",cfg); return source;
 }
}
