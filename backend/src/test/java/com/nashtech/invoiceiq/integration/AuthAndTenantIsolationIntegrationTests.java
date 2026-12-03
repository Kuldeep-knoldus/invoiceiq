package com.nashtech.invoiceiq.integration;

import com.nashtech.invoiceiq.TestcontainersConfiguration;

import com.nashtech.invoiceiq.common.application.TenantContext;
import com.nashtech.invoiceiq.common.domain.Role;
import com.nashtech.invoiceiq.identity.domain.MembershipStatus;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipEntity;
import com.nashtech.invoiceiq.identity.infrastructure.OrganizationMembershipJpaRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthAndTenantIsolationIntegrationTests extends AbstractIntegrationTest {

        private static final String REFRESH_COOKIE_NAME = "invoiceiq_refresh_token";

        @Autowired
        private MockMvc mockMvc;

        @Autowired
        private ObjectMapper objectMapper;

        @Autowired
        private OrganizationMembershipJpaRepository membershipRepository;

        @Autowired
        private TransactionTemplate transactionTemplate;

        @Autowired
        private JdbcTemplate jdbcTemplate;

        @Test
        void registerLoginRefreshRotationAndReuseDetection() throws Exception {
                String slug = "acme-" + UUID.randomUUID().toString().substring(0, 8);
                String email = "admin-" + slug + "@acme.test";

                MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "{{EMAIL}}",
                                                  "password": "StrongPassword!123",
                                                  "displayName": "Acme Admin",
                                                  "organizationName": "Acme Corp",
                                                  "organizationSlug": "{{SLUG}}"
                                                }
                                                """.replace("{{EMAIL}}", email).replace("{{SLUG}}", slug)))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                                .andExpect(jsonPath("$.role").value("ADMIN"))
                                .andReturn();

                Cookie registerCookie = registerResult.getResponse().getCookie(REFRESH_COOKIE_NAME);
                assertThat(registerCookie).isNotNull();
                assertThat(registerCookie.isHttpOnly()).isTrue();

                String accessToken = readField(registerResult, "accessToken");

                // Authenticated /me check
                mockMvc.perform(get("/api/v1/auth/me")
                                .header("Authorization", "Bearer " + accessToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.email").value(email))
                                .andExpect(jsonPath("$.activeRole").value("ADMIN"))
                                .andExpect(jsonPath("$.memberships[0].organizationSlug").value(slug));

                // Wrong password rejected
                mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "{{EMAIL}}",
                                                  "password": "WrongPassword!123"
                                                }
                                                """.replace("{{EMAIL}}", email)))
                                .andExpect(status().isUnauthorized());

                // Login succeeds
                MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "{{EMAIL}}",
                                                  "password": "StrongPassword!123"
                                                }
                                                """.replace("{{EMAIL}}", email)))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                                .andReturn();

                Cookie cookie1 = loginResult.getResponse().getCookie(REFRESH_COOKIE_NAME);
                assertThat(cookie1).isNotNull();

                // Rotate refresh token
                MvcResult refreshResult = mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(cookie1))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                                .andReturn();

                Cookie cookie2 = refreshResult.getResponse().getCookie(REFRESH_COOKIE_NAME);
                assertThat(cookie2).isNotNull();
                assertThat(cookie2.getValue()).isNotEqualTo(cookie1.getValue());

                // Replaying cookie1 triggers family revocation
                mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(cookie1))
                                .andExpect(status().isUnauthorized());

                // Subsequent use of cookie2 in the same family is also rejected
                mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(cookie2))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void logoutRevokesRefreshTokenFamily() throws Exception {
                String slug = "logout-" + UUID.randomUUID().toString().substring(0, 8);
                String email = "user-" + slug + "@acme.test";

                MvcResult registerResult = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "{{EMAIL}}",
                                                  "password": "StrongPassword!123",
                                                  "displayName": "Logout User",
                                                  "organizationName": "Logout Org",
                                                  "organizationSlug": "{{SLUG}}"
                                                }
                                                """.replace("{{EMAIL}}", email).replace("{{SLUG}}", slug)))
                                .andExpect(status().isCreated())
                                .andReturn();

                Cookie cookie = registerResult.getResponse().getCookie(REFRESH_COOKIE_NAME);
                assertThat(cookie).isNotNull();

                MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                                .cookie(cookie))
                                .andExpect(status().isNoContent())
                                .andReturn();

                Cookie cleared = logoutResult.getResponse().getCookie(REFRESH_COOKIE_NAME);
                assertThat(cleared).isNotNull();
                assertThat(cleared.getMaxAge()).isZero();

                mockMvc.perform(post("/api/v1/auth/refresh")
                                .cookie(cookie))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void tenantIsolationAndRlsAndOrganizationSwitching() throws Exception {
                String suffix = UUID.randomUUID().toString().substring(0, 8);
                MvcResult orgAResult = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "a-{{SUFFIX}}@tenant-a.test",
                                                  "password": "StrongPassword!123",
                                                  "displayName": "User A",
                                                  "organizationName": "Tenant A",
                                                  "organizationSlug": "tenant-a-{{SUFFIX}}"
                                                }
                                                """.replace("{{SUFFIX}}", suffix)))
                                .andExpect(status().isCreated())
                                .andReturn();

                MvcResult orgBResult = mockMvc.perform(post("/api/v1/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "email": "b-{{SUFFIX}}@tenant-b.test",
                                                  "password": "StrongPassword!123",
                                                  "displayName": "User B",
                                                  "organizationName": "Tenant B",
                                                  "organizationSlug": "tenant-b-{{SUFFIX}}"
                                                }
                                                """.replace("{{SUFFIX}}", suffix)))
                                .andExpect(status().isCreated())
                                .andReturn();

                String tokenA = readField(orgAResult, "accessToken");
                UUID userAId = UUID.fromString(readField(orgAResult, "userId"));
                UUID orgAId = UUID.fromString(readField(orgAResult, "organizationId"));

                String tokenB = readField(orgBResult, "accessToken");
                UUID orgBId = UUID.fromString(readField(orgBResult, "organizationId"));

                // User A writes a setting in Org A
                mockMvc.perform(put("/api/v1/organizations/current/settings/invoice.tolerance")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "value": { "percent": 2.5 }
                                                }
                                                """))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.settingKey").value("invoice.tolerance"));

                // User B cannot see Org A's organization or settings
                mockMvc.perform(get("/api/v1/organizations/current")
                                .header("Authorization", "Bearer " + tokenB))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(orgBId.toString()));

                mockMvc.perform(get("/api/v1/organizations/current/settings")
                                .header("Authorization", "Bearer " + tokenB))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$").isEmpty());

                // User A cannot switch to Org B without membership
                mockMvc.perform(post("/api/v1/auth/switch-organization")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "organizationId": "{{ORG_ID}}"
                                                }
                                                """.replace("{{ORG_ID}}", orgBId.toString())))
                                .andExpect(status().isForbidden());

                // Grant User A FINANCE_OPERATOR membership in Org B, then switch
                membershipRepository.save(new OrganizationMembershipEntity(
                                UUID.randomUUID(),
                                orgBId,
                                userAId,
                                Role.USER,
                                MembershipStatus.ACTIVE,
                                Instant.now()));

                MvcResult switchResult = mockMvc.perform(post("/api/v1/auth/switch-organization")
                                .header("Authorization", "Bearer " + tokenA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "organizationId": "{{ORG_ID}}"
                                                }
                                                """.replace("{{ORG_ID}}", orgBId.toString())))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.organizationId").value(orgBId.toString()))
                                .andExpect(jsonPath("$.role").value("USER"))
                                .andReturn();

                String switchedToken = readField(switchResult, "accessToken");

                // In Org B as FINANCE_OPERATOR, User A can read Org B but cannot update Org B
                // settings
                mockMvc.perform(get("/api/v1/organizations/current")
                                .header("Authorization", "Bearer " + switchedToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(orgBId.toString()));

                mockMvc.perform(put("/api/v1/organizations/current/settings/invoice.tolerance")
                                .header("Authorization", "Bearer " + switchedToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "value": { "percent": 5.0 }
                                                }
                                                """))
                                .andExpect(status().isForbidden());

                // Verify PostgreSQL RLS directly on unfiltered SQL + HikariCP connection-pool
                // reset
                // (Testcontainers connects as a superuser with BYPASSRLS, so test RLS via a
                // non-superuser role.)
                transactionTemplate.executeWithoutResult(ignored -> {
                        jdbcTemplate.execute(
                                        """
                                                        DO $$
                                                        BEGIN
                                                            IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'rls_verify_role') THEN
                                                                CREATE ROLE rls_verify_role NOSUPERUSER NOBYPASSRLS NOLOGIN;
                                                            END IF;
                                                        END
                                                        $$;
                                                        """);
                        jdbcTemplate.execute("GRANT USAGE ON SCHEMA public TO rls_verify_role");
                        jdbcTemplate.execute("GRANT SELECT ON organization_setting TO rls_verify_role");
                });

                Integer countForOrgA = TenantContext.runWithOrganization(orgAId,
                                () -> transactionTemplate.execute(ignored -> {
                                        jdbcTemplate.execute("SET LOCAL ROLE rls_verify_role");
                                        return jdbcTemplate.queryForObject("SELECT count(*) FROM organization_setting",
                                                        Integer.class);
                                }));
                assertThat(countForOrgA).isEqualTo(1);

                Integer countForOrgB = TenantContext.runWithOrganization(orgBId,
                                () -> transactionTemplate.execute(ignored -> {
                                        jdbcTemplate.execute("SET LOCAL ROLE rls_verify_role");
                                        return jdbcTemplate.queryForObject("SELECT count(*) FROM organization_setting",
                                                        Integer.class);
                                }));
                assertThat(countForOrgB).isZero();

                Integer countWithoutTenant = transactionTemplate.execute(ignored -> {
                        jdbcTemplate.execute("SET LOCAL ROLE rls_verify_role");
                        return jdbcTemplate.queryForObject("SELECT count(*) FROM organization_setting", Integer.class);
                });
                assertThat(countWithoutTenant).isZero();
        }

        private String readField(MvcResult result, String field) throws Exception {
                JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
                return root.get(field).asText();
        }
}
