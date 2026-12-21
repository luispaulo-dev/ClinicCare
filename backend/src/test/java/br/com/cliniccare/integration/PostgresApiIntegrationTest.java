package br.com.cliniccare.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.time.Duration;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integra API, Spring Security, Flyway, JPA, RLS e PostgreSQL real.
 * Requer Docker disponível para o Testcontainers; falha explicitamente se não conseguir iniciar PostgreSQL.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class PostgresApiIntegrationTest {
    private static final String DEMO_PASSWORD = "ClinicCare@2026";
    private static final String OWNER_1 = "proprietaria@cliniccare.demo";
    private static final String OWNER_2 = "andre.proprietario@cliniccare.demo";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
        .withDatabaseName("cliniccare")
        .withUsername("cliniccare")
        .withPassword("cliniccare_dev")
        .withInitScript("db/test-init.sql");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "cliniccare_app");
        registry.add("spring.datasource.password", () -> "cliniccare_app_dev");
        registry.add("spring.flyway.url", POSTGRES::getJdbcUrl);
        registry.add("spring.flyway.user", () -> "cliniccare");
        registry.add("spring.flyway.password", () -> "cliniccare_dev");
        registry.add("app.jwt.secret", () -> "cliniccare-integration-test-secret-at-least-32-bytes");
        registry.add("app.frontend-url", () -> "http://localhost:5174");
        registry.add("app.uploads-dir", () -> System.getProperty("java.io.tmpdir") + "/cliniccare-it-uploads");
        // Massa demo é opt-in: migrations de seed vivem em db/demo, fora do default.
        registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/demo");
        registry.add("app.demo.seed.enabled", () -> "true");
        registry.add("app.billing.simulation", () -> "true");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    private String login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
        return mapper.readTree(result.getResponse().getContentAsByteArray()).path("accessToken").asText();
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    @Test
    void healthAndFlywaySeedAllowLoginAndAuthenticatedClinicRead() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        String token = login(OWNER_1, DEMO_PASSWORD);
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CLINIC_OWNER"));
        mvc.perform(get("/api/clinic").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.name").isNotEmpty());
    }

    @Test
    void loginRejectsBadPasswordAndPendingEmployeeCannotAuthenticate() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", OWNER_1, "password", "senha-incorreta"))))
            .andExpect(status().isUnauthorized());

        String ownerToken = login(OWNER_1, DEMO_PASSWORD);
        MvcResult invitationResult = mvc.perform(post("/api/team/invitations")
                .header("Authorization", "Bearer " + ownerToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"THERAPIST\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.link").isNotEmpty()).andReturn();
        String link = json(invitationResult).path("link").asText();
        // Token vai no fragmento (#convite=) para não ficar em log/histórico de servidor.
        assertTrue(link.contains("#convite="), "O link do convite deve trazer o token no fragmento.");
        String fragment = UriComponentsBuilder.fromUriString(link).build().getFragment();
        String token = null;
        if (fragment != null) {
            for (String part : fragment.split("&")) {
                if (part.startsWith("convite=")) {
                    token = java.net.URLDecoder.decode(part.substring("convite=".length()), java.nio.charset.StandardCharsets.UTF_8);
                }
            }
        }
        if (token == null) {
            token = UriComponentsBuilder.fromUriString(link).build().getQueryParams().getFirst("convite");
        }
        assertNotNull(token);
        assertFalse(token.isBlank());

        mvc.perform(get("/api/auth/invitations/{token}", token))
            .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("THERAPIST"));

        String email = "integration-employee-" + UUID.randomUUID() + "@cliniccare.demo";
        MvcResult registration = mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "accountType", "EMPLOYEE", "invitationToken", token,
                    "fullName", "Funcionário de integração", "email", email, "password", "SenhaIntegracao#2026"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PENDING_APPROVAL")).andReturn();
        assertTrue(json(registration).path("message").asText().contains("revisar"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", email, "password", "SenhaIntegracao#2026"))))
            .andExpect(status().isUnauthorized());
    }


    @Test
    void cadastroDePacienteExigeAceiteDePrivacidadeECodigoIndividual() throws Exception {
        // Diretório público de clínicas foi removido: sem enumeração por slug.
        JsonNode clinics = json(mvc.perform(get("/api/auth/clinics")).andExpect(status().isOk()).andReturn());
        assertTrue(clinics.isArray() && clinics.isEmpty(), "A lista pública de clínicas deve ser vazia.");

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "accountType", "PATIENT",
                    "fullName", "Paciente sem aceite",
                    "email", "patient-no-consent-" + UUID.randomUUID() + "@cliniccare.demo",
                    "password", "SenhaIntegracao#2026", "termsAccepted", false))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(containsString("Política de Privacidade")));

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "accountType", "PATIENT",
                    "fullName", "Paciente sem código",
                    "email", "patient-no-code-" + UUID.randomUUID() + "@cliniccare.demo",
                    "password", "SenhaIntegracao#2026", "termsAccepted", true))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.erro").value(containsString("código individual")));
    }

    @Test
    void cadastroDePacienteComCodigoEmitidoPelaClinicaEPermitido() throws Exception {
        String owner = login(OWNER_1, DEMO_PASSWORD);
        // Cria paciente novo para não colidir com vínculos da massa demo.
        MvcResult created = mvc.perform(post("/api/patients")
                .header("Authorization", "Bearer " + owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "fullName", "Paciente Integração Portal",
                    "email", "paciente-portal-" + UUID.randomUUID() + "@cliniccare.demo"))))
            .andExpect(status().isOk()).andReturn();
        String patientId = json(created).path("id").asText();
        assertFalse(patientId.isBlank());

        MvcResult access = mvc.perform(post("/api/patients/{id}/portal-access", patientId)
                .header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.code").isNotEmpty()).andReturn();
        String code = json(access).path("code").asText();

        String email = "patient-with-code-" + UUID.randomUUID() + "@cliniccare.demo";
        MvcResult registration = mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "accountType", "PATIENT", "portalLinkCode", code,
                    "fullName", "Paciente com código", "email", email,
                    "password", "SenhaIntegracao#2026", "termsAccepted", true))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING_EMAIL_CONFIRMATION"))
            .andReturn();
        assertTrue(json(registration).path("auth").isMissingNode() || json(registration).path("auth").isNull(),
            "Sem sessão antes de confirmar o e-mail.");

        // Login bloqueado até confirmar; reenvio responde genérico.
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", email, "password", "SenhaIntegracao#2026"))))
            .andExpect(status().isForbidden());
        MvcResult resendKnown = mvc.perform(post("/api/auth/resend-confirmation").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", email))))
            .andExpect(status().isOk()).andReturn();
        MvcResult resendUnknown = mvc.perform(post("/api/auth/resend-confirmation").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("email", "ninguem-" + UUID.randomUUID() + "@cliniccare.demo"))))
            .andExpect(status().isOk()).andReturn();
        assertEquals(json(resendKnown).path("mensagem").asText(), json(resendUnknown).path("mensagem").asText());

        // Sem provedor de e-mail ainda, o link sai no log; aqui plantamos um
        // token conhecido (só o hash no banco) pra exercitar o endpoint.
        String rawToken = "token-integracao-" + UUID.randomUUID();
        String tokenHash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
            .digest(rawToken.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        jdbc.update("insert into auth_email_tokens (user_id, purpose, token_hash, expires_at) "
            + "select id, 'EMAIL_CONFIRMATION', ?, now() + interval '1 hour' from app_users where email = ?",
            tokenHash, email);
        mvc.perform(post("/api/auth/confirm-email").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("token", rawToken))))
            .andExpect(status().isOk());
        // Link é de uso único.
        mvc.perform(post("/api/auth/confirm-email").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("token", rawToken))))
            .andExpect(status().isBadRequest());
        String patientToken = login(email, "SenhaIntegracao#2026");
        mvc.perform(get("/api/portal/profile").header("Authorization", "Bearer " + patientToken))
            .andExpect(status().isOk());

        // Código é de uso único: reutilizar deve falhar.
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "accountType", "PATIENT", "portalLinkCode", code,
                    "fullName", "Paciente reutilizando código",
                    "email", "patient-reuse-" + UUID.randomUUID() + "@cliniccare.demo",
                    "password", "SenhaIntegracao#2026", "termsAccepted", true))))
            .andExpect(status().isBadRequest());
    }

    @Test
    void portalPacienteListaClinicasEVaiTrocarContextoComNovoToken() throws Exception {
        String patientToken = login("joao.paciente@cliniccare.demo", DEMO_PASSWORD);
        MvcResult clinicsResult = mvc.perform(get("/api/portal/clinics")
                .header("Authorization", "Bearer " + patientToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))))
            .andReturn();
        JsonNode clinics = json(clinicsResult);
        String otherTenant = null;
        for (JsonNode clinic : clinics) {
            if (!clinic.path("current").asBoolean()) { otherTenant = clinic.path("tenantId").asText(); break; }
        }
        assertNotNull(otherTenant, "A massa de integração deve possuir ao menos duas clínicas vinculadas ao paciente.");

        mvc.perform(post("/api/portal/clinics/link")
                .header("Authorization", "Bearer " + patientToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of("code", "CODIGO-INVALIDO"))))
            .andExpect(status().isBadRequest());

        MvcResult switched = mvc.perform(post("/api/portal/clinics/{tenantId}/switch", otherTenant)
                .header("Authorization", "Bearer " + patientToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$.user.tenantId").value(otherTenant)).andReturn();
        String switchedToken = json(switched).path("accessToken").asText();
        mvc.perform(get("/api/portal/appointments").header("Authorization", "Bearer " + switchedToken))
            .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(2))));
        mvc.perform(get("/api/portal/profile").header("Authorization", "Bearer " + switchedToken))
            .andExpect(status().isOk());
    }

    @Test
    void tenantNaoConsegueAbrirPacienteDeOutraClinica() throws Exception {
        String ownerOne = login(OWNER_1, DEMO_PASSWORD);
        String ownerTwo = login(OWNER_2, DEMO_PASSWORD);
        MvcResult otherPatients = mvc.perform(get("/api/patients?status=ALL").header("Authorization", "Bearer " + ownerTwo))
            .andExpect(status().isOk()).andReturn();
        JsonNode list = json(otherPatients);
        assertTrue(list.isArray() && !list.isEmpty(), "A segunda clínica deve ter paciente de demonstração.");
        String foreignId = list.get(0).path("id").asText();
        mvc.perform(get("/api/patients/{id}", foreignId).header("Authorization", "Bearer " + ownerOne))
            .andExpect(status().isNotFound());
    }

    @Test
    void matrizDeAcessoBloqueiaModulosIncompativeisComCadaPapel() throws Exception {
        String coordinator = login("coordinator1.clinica1@cliniccare.demo", DEMO_PASSWORD);
        mvc.perform(get("/api/finance/summary").header("Authorization", "Bearer " + coordinator))
            .andExpect(status().isForbidden());
        mvc.perform(post("/api/finance/entries").header("Authorization", "Bearer " + coordinator)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"entryType":"EXPENSE","description":"Teste de permissão","amount":10.00,"dueDate":"2026-12-20"}
                    """))
            .andExpect(status().isForbidden());

        String therapist = login("terapeuta@cliniccare.demo", DEMO_PASSWORD);
        mvc.perform(get("/api/finance/summary").header("Authorization", "Bearer " + therapist))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/clinical-records?patientId=" + UUID.randomUUID())
                .header("Authorization", "Bearer " + therapist))
            .andExpect(status().isForbidden());

        String receptionist = login("recepcao@cliniccare.demo", DEMO_PASSWORD);
        mvc.perform(get("/api/finance/summary").header("Authorization", "Bearer " + receptionist))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/team").header("Authorization", "Bearer " + receptionist))
            .andExpect(status().isForbidden());

        String staff = login("staff1.clinica1@cliniccare.demo", DEMO_PASSWORD);
        String from = Instant.now().minusSeconds(86400).toString();
        String to = Instant.now().plusSeconds(86400).toString();
        mvc.perform(get("/api/staff/schedule").param("from", from).param("to", to)
                .header("Authorization", "Bearer " + staff))
            .andExpect(status().isOk());
        mvc.perform(get("/api/patients").header("Authorization", "Bearer " + staff))
            .andExpect(status().isForbidden());

        String admin = login("clinic_admin1.clinica1@cliniccare.demo", DEMO_PASSWORD);
        // Admin agenda (não é 403 de permissão); IDs inexistentes geram erro de negócio/validação.
        mvc.perform(post("/api/appointments").header("Authorization", "Bearer " + admin)
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(java.util.Map.of(
                    "patientId", UUID.randomUUID(), "therapistId", UUID.randomUUID(), "title", "Teste",
                    "startsAt", Instant.now().plusSeconds(3600), "endsAt", Instant.now().plusSeconds(7200)))))
            .andExpect(status().is(not(403)));
        // Mas admin não acessa prontuário nem LGPD.
        mvc.perform(get("/api/clinical-records?patientId=" + UUID.randomUUID())
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isForbidden());
    }

    @Test
    void agendaIntegraCriacaoConflitoEBloqueioDeConclusaoAntecipada() throws Exception {
        String owner = login(OWNER_1, DEMO_PASSWORD);
        MvcResult patientsResult = mvc.perform(get("/api/patients?status=ACTIVE")
                .header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andReturn();
        JsonNode patientRows = json(patientsResult);
        assertTrue(patientRows.isArray() && !patientRows.isEmpty());
        String patientId = patientRows.get(0).path("id").asText();

        MvcResult resourcesResult = mvc.perform(get("/api/appointments/resources")
                .header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andReturn();
        JsonNode therapistRows = json(resourcesResult).path("therapists");
        assertTrue(therapistRows.isArray() && !therapistRows.isEmpty());
        String therapistId = therapistRows.get(0).path("id").asText();

        Instant start = Instant.now().plus(Duration.ofDays(420)).truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        Instant end = start.plus(Duration.ofMinutes(50));
        byte[] request = mapper.writeValueAsBytes(java.util.Map.of(
            "patientId", patientId, "therapistId", therapistId, "title", "Atendimento de integração",
            "startsAt", start, "endsAt", end, "status", "SCHEDULED", "recurrenceCount", 2
        ));
        MvcResult created = mvc.perform(post("/api/appointments")
                .header("Authorization", "Bearer " + owner)
                .contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
            .andExpect(jsonPath("$[0].status").value("SCHEDULED")).andReturn();
        JsonNode createdRows = json(created);
        String appointmentId = createdRows.get(0).path("id").asText();
        Instant secondStart = Instant.parse(createdRows.get(1).path("startsAt").asText());
        assertEquals(start.plus(Duration.ofDays(7)), secondStart, "A recorrência semanal deve avançar exatamente sete dias.");

        mvc.perform(patch("/api/appointments/{id}/status", appointmentId)
                .header("Authorization", "Bearer " + owner)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"COMPLETED\"}"))
            .andExpect(status().isBadRequest());

        mvc.perform(post("/api/appointments")
                .header("Authorization", "Bearer " + owner)
                .contentType(MediaType.APPLICATION_JSON).content(request))
            .andExpect(status().isBadRequest());

        mvc.perform(get("/api/appointments/{id}", appointmentId)
                .header("Authorization", "Bearer " + owner))
            .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SCHEDULED"));
    }

    @Test
    void pacienteNaoAcessaApiAdministrativaMasAcessaPortal() throws Exception {
        String token = login("joao.paciente@cliniccare.demo", DEMO_PASSWORD);
        mvc.perform(get("/api/portal/profile").header("Authorization", "Bearer " + token))
            .andExpect(status().isOk());
        mvc.perform(get("/api/patients").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
        mvc.perform(get("/api/finance/summary").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden());
    }
}
