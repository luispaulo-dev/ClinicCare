package br.com.cliniccare.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/**
 * Etapa 0 do roadmap v1.0: prova de isolamento entre tenants.
 *
 * Cria massa propria em 4 clinicas da demo (2 clinicas + 2 autonomos) e tenta,
 * em matriz completa, cada tenant acessar recurso de TODOS os outros:
 * ler, editar e apagar via API com token valido do invasor e o ID real do
 * recurso alheio. Depois repete direto no banco, com o papel runtime da
 * aplicacao, para provar que o isolamento vem da policy de RLS e nao so do
 * codigo da API. Qualquer policy errada faz algum destes testes falhar.
 *
 * Requer Docker disponivel para o Testcontainers, igual ao
 * PostgresApiIntegrationTest.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
class TenantIsolationMatrixTest {
    private static final String DEMO_PASSWORD = "ClinicCare@2026";
    private static final List<String> OWNER_EMAILS = List.of(
        "proprietaria@cliniccare.demo",
        "andre.proprietario@cliniccare.demo",
        "autonomo.ana@cliniccare.demo",
        "autonomo.marcos@cliniccare.demo");

    /** Tabelas com tenant_id protegidas por RLS. */
    private static final List<String> RLS_TABLES = List.of(
        "subscriptions", "units", "sectors", "specialties", "patients",
        "patient_provider_links", "appointments", "clinical_records",
        "clinical_attachments", "cost_centers", "financial_entries",
        "notifications", "catalog_records", "audit_events", "consents",
        "patient_portal_memberships", "team_invitations",
        "patient_portal_link_codes");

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
        registry.add("spring.flyway.locations", () -> "classpath:db/migration,classpath:db/demo");
        registry.add("app.demo.seed.enabled", () -> "true");
        registry.add("app.billing.simulation", () -> "true");
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired DataSource dataSource;

    private record TenantFixture(String ownerEmail, String token, String tenantId, String ownerId,
                                 String marker, String patientId, String appointmentId,
                                 String recordId, String financeId) {}

    private static List<TenantFixture> tenants;

    @BeforeEach
    void criarMassaDeCadaTenant() throws Exception {
        if (tenants != null) return;
        List<TenantFixture> fixtures = new ArrayList<>();
        for (int i = 0; i < OWNER_EMAILS.size(); i++) {
            String email = OWNER_EMAILS.get(i);
            String token = login(email);
            JsonNode me = json(call(get("/api/auth/me"), token, 200));
            String marker = "IsolamentoTenant" + i + "-" + UUID.randomUUID().toString().substring(0, 8);

            JsonNode patient = json(call(post("/api/patients").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of(
                    "fullName", "Paciente " + marker,
                    "email", "paciente." + marker.toLowerCase() + "@cliniccare.demo"))), token, 200));
            String patientId = patient.path("id").asText();
            assertFalse(patientId.isBlank(), "Paciente do tenant " + i + " deveria ser criado.");

            JsonNode resources = json(call(get("/api/appointments/resources"), token, 200));
            JsonNode therapists = resources.path("therapists");
            assertTrue(therapists.isArray() && !therapists.isEmpty(),
                "Tenant " + i + " deveria ter profissional para agendar.");
            String therapistId = therapists.get(0).path("id").asText();

            // Horario bem no futuro e com deslocamento aleatorio para nao
            // colidir com a massa demo nem com execucoes anteriores do teste.
            Instant start = Instant.now()
                .plus(Duration.ofDays(500 + i * 10L + (UUID.randomUUID().hashCode() & 0x7FF)))
                .plus(Duration.ofMinutes(60L + (UUID.randomUUID().hashCode() & 0x3FF)))
                .truncatedTo(ChronoUnit.MINUTES);
            JsonNode appointments = json(call(post("/api/appointments").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of(
                    "patientId", patientId, "therapistId", therapistId,
                    "title", "Consulta " + marker,
                    "startsAt", start, "endsAt", start.plus(Duration.ofMinutes(50)),
                    "status", "SCHEDULED"))), token, 200));
            String appointmentId = appointments.get(0).path("id").asText();
            assertFalse(appointmentId.isBlank(), "Consulta do tenant " + i + " deveria ser criada.");

            // Prontuario so pode ser criado por profissional assistencial:
            // usa o token do terapeuta da consulta (no autonomo, o proprio dono).
            String recordToken = token;
            JsonNode team = json(call(get("/api/team"), token, 200));
            for (JsonNode member : team) {
                if (therapistId.equals(member.path("id").asText())
                        && !email.equals(member.path("email").asText())) {
                    recordToken = login(member.path("email").asText());
                }
            }
            JsonNode record = json(call(post("/api/clinical-records").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of(
                    "patientId", patientId, "appointmentId", appointmentId,
                    "title", "Prontuario " + marker,
                    "content", Map.of("texto", "conteudo sigiloso " + marker),
                    "recordType", "EVOLUTION"))), recordToken, 200));
            String recordId = record.path("id").asText();
            assertFalse(recordId.isBlank(), "Prontuario do tenant " + i + " deveria ser criado.");

            JsonNode entry = json(call(post("/api/finance/entries").contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of(
                    "entryType", "INCOME", "description", "Lancamento " + marker,
                    "amount", 123.45, "dueDate", "2027-01-10", "patientId", patientId))), token, 200));
            String financeId = entry.path("id").asText();
            assertFalse(financeId.isBlank(), "Lancamento do tenant " + i + " deveria ser criado.");

            fixtures.add(new TenantFixture(email, token,
                me.path("tenantId").asText(), me.path("userId").asText(), marker,
                patientId, appointmentId, recordId, financeId));
        }
        assertEquals(OWNER_EMAILS.size(),
            fixtures.stream().map(TenantFixture::tenantId).distinct().count(),
            "Cada proprietario demo deve pertencer a um tenant diferente.");
        tenants = fixtures;
    }

    @Test
    void matrizCompletaNenhumTenantLeEditaOuApagaDadoDeOutroViaApi() throws Exception {
        List<String> vazamentos = new ArrayList<>();
        for (TenantFixture invasor : tenants) {
            for (TenantFixture dono : tenants) {
                if (invasor.tenantId().equals(dono.tenantId())) continue;
                String ctx = invasor.ownerEmail() + " -> dado de " + dono.ownerEmail();
                String t = invasor.token();

                // Pacientes: ler, exportar, gerar acesso ao portal, editar, apagar.
                expectBlocked(vazamentos, ctx + " GET paciente",
                    call(get("/api/patients/{id}", dono.patientId()), t));
                expectBlocked(vazamentos, ctx + " GET exportacao LGPD",
                    call(get("/api/patients/{id}/data-export", dono.patientId()), t));
                expectBlocked(vazamentos, ctx + " POST portal-access",
                    call(post("/api/patients/{id}/portal-access", dono.patientId()), t));
                expectBlocked(vazamentos, ctx + " PUT paciente",
                    call(put("/api/patients/{id}", dono.patientId()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(Map.of("fullName", "INVADIDO " + invasor.marker()))), t));
                expectBlocked(vazamentos, ctx + " DELETE paciente",
                    call(delete("/api/patients/{id}", dono.patientId()), t));

                // Agenda: ler, mudar status, apagar.
                expectBlocked(vazamentos, ctx + " GET consulta",
                    call(get("/api/appointments/{id}", dono.appointmentId()), t));
                expectBlocked(vazamentos, ctx + " PATCH status consulta",
                    call(patch("/api/appointments/{id}/status", dono.appointmentId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELED\"}"), t));
                expectBlocked(vazamentos, ctx + " DELETE consulta",
                    call(delete("/api/appointments/{id}", dono.appointmentId()), t));

                // Prontuario: ler, listar pelo paciente, editar, assinar, anexos.
                expectBlocked(vazamentos, ctx + " GET prontuario",
                    call(get("/api/clinical-records/{id}", dono.recordId()), t));
                JsonNode listaProntuario = json(call(
                    get("/api/clinical-records").param("patientId", dono.patientId()), t));
                if (listaProntuario.isArray() && !listaProntuario.isEmpty()) {
                    vazamentos.add(ctx + " GET lista de prontuarios retornou " + listaProntuario.size() + " item(ns)");
                }
                expectBlocked(vazamentos, ctx + " PUT prontuario",
                    call(put("/api/clinical-records/{id}", dono.recordId()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(Map.of(
                            "patientId", dono.patientId(), "title", "INVADIDO",
                            "content", Map.of("texto", "invadido"), "recordType", "EVOLUTION"))), t));
                expectBlocked(vazamentos, ctx + " POST assinar prontuario",
                    call(post("/api/clinical-records/{id}/sign", dono.recordId()), t));
                expectBlocked(vazamentos, ctx + " GET anexos do prontuario",
                    call(get("/api/clinical-records/{id}/attachments", dono.recordId()), t));

                // Financeiro: ler, editar, baixar, apagar.
                expectBlocked(vazamentos, ctx + " GET lancamento",
                    call(get("/api/finance/entries/{id}", dono.financeId()), t));
                expectBlocked(vazamentos, ctx + " PUT lancamento",
                    call(put("/api/finance/entries/{id}", dono.financeId()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(Map.of(
                            "entryType", "INCOME", "description", "INVADIDO",
                            "amount", 1, "dueDate", "2027-01-10"))), t));
                expectBlocked(vazamentos, ctx + " PATCH baixar lancamento",
                    call(patch("/api/finance/entries/{id}/settle", dono.financeId())
                        .contentType(MediaType.APPLICATION_JSON).content("{}"), t));
                expectBlocked(vazamentos, ctx + " DELETE lancamento",
                    call(delete("/api/finance/entries/{id}", dono.financeId()), t));

                // Equipe: editar ou desativar usuario de outro tenant.
                expectBlocked(vazamentos, ctx + " PUT membro da equipe",
                    call(put("/api/team/{id}", dono.ownerId()).contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsBytes(Map.of(
                            "fullName", "INVADIDO", "email", dono.ownerEmail(), "role", "RECEPTIONIST"))), t));
                expectBlocked(vazamentos, ctx + " PATCH status membro da equipe",
                    call(patch("/api/team/{id}/status", dono.ownerId())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"), t));
            }
        }
        assertTrue(vazamentos.isEmpty(),
            "Vazamento entre tenants detectado:\n - " + String.join("\n - ", vazamentos));

        // Depois de todas as tentativas, o dado de cada dono continua intacto.
        for (TenantFixture dono : tenants) {
            JsonNode patient = json(call(get("/api/patients/{id}", dono.patientId()), dono.token(), 200));
            assertEquals("Paciente " + dono.marker(), patient.path("fullName").asText());
            JsonNode appointment = json(call(get("/api/appointments/{id}", dono.appointmentId()), dono.token(), 200));
            assertEquals("SCHEDULED", appointment.path("status").asText());
            JsonNode record = json(call(get("/api/clinical-records/{id}", dono.recordId()), dono.token(), 200));
            assertEquals("Prontuario " + dono.marker(), record.path("title").asText());
            JsonNode entry = json(call(get("/api/finance/entries/{id}", dono.financeId()), dono.token(), 200));
            assertEquals("Lancamento " + dono.marker(), entry.path("description").asText());
        }
    }

    @Test
    void listagensNuncaTrazemItemDeOutroTenant() throws Exception {
        for (TenantFixture atual : tenants) {
            String pacientes = body(call(get("/api/patients").param("status", "ALL"), atual.token(), 200));
            String financeiro = body(call(get("/api/finance/entries"), atual.token(), 200));
            Instant from = Instant.now().plus(Duration.ofDays(400));
            Instant to = Instant.now().plus(Duration.ofDays(4000));
            String agenda = body(call(get("/api/appointments")
                .param("from", from.toString()).param("to", to.toString()), atual.token(), 200));
            String equipe = body(call(get("/api/team"), atual.token(), 200));

            assertTrue(pacientes.contains(atual.marker()), "Lista de pacientes deveria trazer o proprio paciente.");
            assertTrue(financeiro.contains(atual.marker()), "Lista financeira deveria trazer o proprio lancamento.");
            assertTrue(agenda.contains(atual.marker()), "Agenda deveria trazer a propria consulta.");
            for (TenantFixture outro : tenants) {
                if (outro.tenantId().equals(atual.tenantId())) continue;
                String ctx = atual.ownerEmail() + " listando dado de " + outro.ownerEmail();
                assertFalse(pacientes.contains(outro.marker()), ctx + " (pacientes)");
                assertFalse(pacientes.contains(outro.patientId()), ctx + " (pacientes/id)");
                assertFalse(financeiro.contains(outro.marker()), ctx + " (financeiro)");
                assertFalse(financeiro.contains(outro.financeId()), ctx + " (financeiro/id)");
                assertFalse(agenda.contains(outro.marker()), ctx + " (agenda)");
                assertFalse(agenda.contains(outro.appointmentId()), ctx + " (agenda/id)");
                assertFalse(equipe.contains(outro.ownerEmail()), ctx + " (equipe)");
            }
        }
    }

    @Test
    void papeisInternosTambemNaoAlcancamDadoDeOutroTenant() throws Exception {
        // Papeis da clinica 1 tentando dado de todas as outras clinicas.
        List<String> papeis = List.of(
            "clinic_admin1.clinica1@cliniccare.demo",
            "coordinator1.clinica1@cliniccare.demo",
            "recepcao@cliniccare.demo",
            "terapeuta@cliniccare.demo");
        TenantFixture clinica1 = tenants.get(0);
        List<String> vazamentos = new ArrayList<>();
        for (String papel : papeis) {
            String token = login(papel);
            for (TenantFixture dono : tenants) {
                if (dono.tenantId().equals(clinica1.tenantId())) continue;
                String ctx = papel + " -> dado de " + dono.ownerEmail();
                expectBlocked(vazamentos, ctx + " GET paciente",
                    call(get("/api/patients/{id}", dono.patientId()), token));
                expectBlocked(vazamentos, ctx + " GET prontuario",
                    call(get("/api/clinical-records/{id}", dono.recordId()), token));
                expectBlocked(vazamentos, ctx + " GET lancamento",
                    call(get("/api/finance/entries/{id}", dono.financeId()), token));
                expectBlocked(vazamentos, ctx + " GET consulta",
                    call(get("/api/appointments/{id}", dono.appointmentId()), token));
            }
        }
        assertTrue(vazamentos.isEmpty(),
            "Vazamento entre tenants por papel interno:\n - " + String.join("\n - ", vazamentos));
    }

    @Test
    void rlsDiretoNoBancoIsolaTodasAsTabelasEmTodosOsPares() throws Exception {
        List<String> vazamentos = new ArrayList<>();
        try (Connection conn = dataSource.getConnection()) {
            conn.setAutoCommit(false);
            for (TenantFixture atual : tenants) {
                setTenant(conn, atual.tenantId());
                // Sanidade: no proprio contexto, o proprio dado aparece.
                assertEquals(1, count(conn,
                    "SELECT count(*) FROM patients WHERE id = ?::uuid", atual.patientId()),
                    "RLS deveria deixar o tenant ver o proprio paciente.");
                for (TenantFixture outro : tenants) {
                    if (outro.tenantId().equals(atual.tenantId())) continue;
                    for (String tabela : RLS_TABLES) {
                        long visiveis = count(conn,
                            "SELECT count(*) FROM " + tabela + " WHERE tenant_id = ?::uuid",
                            outro.tenantId());
                        if (visiveis > 0) {
                            vazamentos.add("contexto " + atual.ownerEmail() + " enxerga " + visiveis
                                + " linha(s) de " + outro.ownerEmail() + " em " + tabela);
                        }
                    }
                    // Escrita direta em dado alheio nao pode afetar linha nenhuma.
                    int atualizados = update(conn,
                        "UPDATE patients SET full_name = 'INVADIDO' WHERE id = ?::uuid", outro.patientId());
                    int apagados = update(conn,
                        "DELETE FROM financial_entries WHERE id = ?::uuid", outro.financeId());
                    if (atualizados > 0 || apagados > 0) {
                        vazamentos.add("contexto " + atual.ownerEmail() + " alterou dado de "
                            + outro.ownerEmail() + " direto no banco (update=" + atualizados
                            + ", delete=" + apagados + ")");
                    }
                }
            }
            // Sem contexto de tenant, nada de dado de clinica pode aparecer.
            try (Statement st = conn.createStatement()) {
                st.execute("SELECT set_config('app.tenant_id', '', true)");
            }
            for (String tabela : RLS_TABLES) {
                long visiveis = count(conn, "SELECT count(*) FROM " + tabela, null);
                if (visiveis > 0) {
                    vazamentos.add("sem contexto de tenant, " + tabela + " expoe " + visiveis + " linha(s)");
                }
            }
            conn.rollback();
        }
        assertTrue(vazamentos.isEmpty(),
            "Policy de RLS furada:\n - " + String.join("\n - ", vazamentos));
    }

    private void setTenant(Connection conn, String tenantId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT set_config('app.tenant_id', ?, true)")) {
            ps.setString(1, tenantId);
            ps.execute();
        }
    }

    private long count(Connection conn, String sql, String param) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            if (param != null) ps.setString(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getLong(1);
            }
        }
    }

    private int update(Connection conn, String sql, String param) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, param);
            return ps.executeUpdate();
        }
    }

    private void expectBlocked(List<String> vazamentos, String ctx, MvcResult result) {
        int status = result.getResponse().getStatus();
        if (status != 403 && status != 404) {
            vazamentos.add(ctx + " respondeu HTTP " + status + " (esperado 403/404): " + bodyQuiet(result));
        }
    }

    private String login(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(mapper.writeValueAsBytes(Map.of("email", email, "password", DEMO_PASSWORD))))
            .andReturn();
        assertEquals(200, result.getResponse().getStatus(), "Login demo deveria funcionar: " + email);
        return json(result).path("accessToken").asText();
    }

    private MvcResult call(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.header("Authorization", "Bearer " + token)).andReturn();
    }

    private MvcResult call(MockHttpServletRequestBuilder request, String token, int expected) throws Exception {
        MvcResult result = call(request, token);
        assertEquals(expected, result.getResponse().getStatus(),
            () -> "Esperado HTTP " + expected + ", veio " + result.getResponse().getStatus()
                + ": " + bodyQuiet(result));
        return result;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return mapper.readTree(result.getResponse().getContentAsByteArray());
    }

    private String body(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }

    private String bodyQuiet(MvcResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (Exception e) {
            return "<sem corpo>";
        }
    }
}
