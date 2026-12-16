package com.trezora.eventbooking.identity;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import com.trezora.eventbooking.TestcontainersConfiguration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest()
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "secret123";

    @Autowired
    MockMvc mockMvc;
    @Autowired
    JdbcTemplate jdbc;

    // ---------- register ----------

    @Test
    void register_return201_andStoresBcryptHash() throws Exception {

        String email = uniqueEmail();

        register(email)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.roles[0]").value("ATTENDEE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        String hash = jdbc.queryForObject("select password_hash from users where email = ?", String.class, email);

        assertThat(hash).startsWith("{bcrypt}");

    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {

        String email = uniqueEmail();

        register(email).andExpect(status().isCreated());

        register(email)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void register_invalidInput_returns400WithFieldErrors() throws Exception {

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"abc","password":"123","displayName":""}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());
    }

    // ---------- login ----------

    @Test
    void login_wrongPassword_returns401() throws Exception {

        String email = registeredUser();

        login(email, "wrongpass").andExpect(status().isUnauthorized());

    }

    @Test
    void login_isLockedAfterTooManyFailures() throws Exception {

        String email = registeredUser();

        for (int i = 0; i < 3; i++) {
            login(email, "wrongpass").andExpect(status().isUnauthorized());
        }

        login(email, PASSWORD).andExpect(status().isUnauthorized());
    }

    // ---------- protected endpoints ----------

    @Test
    void currentUser_withToken_returns200() throws Exception {

        String email = registeredUser();
        Tokens tokens = loginOk(email);

        mockMvc.perform(get("/api/user").header("Authorization", "Bearer " + tokens.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void currentUser_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/user")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminEndpoint_asAttendee_returns403() throws Exception {

        Tokens tokens = loginOk(registeredUser());

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + tokens.access()))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminSearch_returnsPagedResponse() throws Exception {
        String admin = adminToken();

        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").isNumber());
    }

    @Test
    void adminSearch_filtersByEmail() throws Exception {
        String admin = adminToken();
        String email = registeredUser();

        mockMvc.perform(get("/api/users")
                        .param("email", email)
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(email));
    }

    @Test
    void adminSearch_filtersByRole() throws Exception {
        String admin = adminToken();

        mockMvc.perform(get("/api/users")
                        .param("role", "ADMIN")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.content[*].roles[*]").value(org.hamcrest.Matchers.hasItem("ADMIN")));
    }

    @Test
    void adminGetUser_returnsDetails() throws Exception {
        String admin = adminToken();
        String email = registeredUser();
        UUID id = jdbc.queryForObject("select id from users where email = ?", UUID.class, email);

        mockMvc.perform(get("/api/users/{id}", id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void adminGetUser_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/users/{id}", UUID.randomUUID())
                        .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminDisableUser_blocksLoginAndRefresh() throws Exception {
        String admin = adminToken();
        String email = registeredUser();
        Tokens userTokens = loginOk(email);
        UUID id = jdbc.queryForObject("select id from users where email = ?", UUID.class, email);

        mockMvc.perform(post("/api/users/{id}/disable", id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        login(email, PASSWORD).andExpect(status().isUnauthorized());
        refresh(userTokens.refresh()).andExpect(status().isUnauthorized());
    }

    @Test
    void adminDisableSelf_returns409() throws Exception {
        String email = registeredUser();
        jdbc.update("insert into user_roles (user_id, role) select id, 'ADMIN' from users where email = ?", email);
        String admin = loginOk(email).access();
        UUID id = jdbc.queryForObject("select id from users where email = ?", UUID.class, email);

        mockMvc.perform(post("/api/users/{id}/disable", id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());
    }

    @Test
    void adminEnable_allowsLoginAgain() throws Exception {
        String admin = adminToken();
        String email = registeredUser();
        UUID id = userId(email);

        mockMvc.perform(post("/api/users/{id}/disable", id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        login(email, PASSWORD).andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/users/{id}/enable", id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        loginOk(email);
    }

    @Test
    void adminUnlock_allowsLoginBeforeLockExpires() throws Exception {
        String admin = adminToken();
        String email = registeredUser();

        for (int i = 0; i < 3; i++) {
            login(email, "wrongpass").andExpect(status().isUnauthorized());
        }
        login(email, PASSWORD).andExpect(status().isUnauthorized());   // locked

        mockMvc.perform(post("/api/users/{id}/unlock", userId(email)).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
        loginOk(email);
    }

    @Test
    void adminGrantOrganizer_appearsAfterNextLogin() throws Exception {
        String admin = adminToken();
        String email = registeredUser();

        mockMvc.perform(post("/api/users/{id}/roles/ORGANIZER", userId(email))
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());

        String token = loginOk(email).access();
        mockMvc.perform(get("/api/user").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.roles", org.hamcrest.Matchers.hasItem("ORGANIZER")));
    }

    @Test
    void adminRevokeLastRole_returns409() throws Exception {
        String admin = adminToken();
        String email = registeredUser();   // has only ATTENDEE

        mockMvc.perform(delete("/api/users/{id}/roles/ATTENDEE", userId(email))
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());
    }

    @Test
    void adminRevokeOwnAdmin_returns409() throws Exception {
        String email = registeredUser();
        jdbc.update("insert into user_roles (user_id, role) select id, 'ADMIN' from users where email = ?", email);
        String admin = loginOk(email).access();

        mockMvc.perform(delete("/api/users/{id}/roles/ADMIN", userId(email))
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isConflict());
    }

    // ---------- refresh / logout ----------

    @Test
    void refresh_rotatesToken() throws Exception {

        Tokens first = loginOk(registeredUser());

        Tokens second = refreshOk(first.refresh());

        assertThat(second.refresh()).isNotEqualTo(first.refresh());
    }

    @Test
    void refresh_reusingOldToken_revokesWholeFamily() throws Exception {

        Tokens first = loginOk(registeredUser());

        Tokens second = refreshOk(first.refresh());

        refresh(first.refresh()).andExpect(status().isUnauthorized());

        refresh(second.refresh()).andExpect(status().isUnauthorized());
    }

    @Test
    void logout_thenRefresh_returns401() throws Exception {

        Tokens tokens = loginOk(registeredUser());

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshBody(tokens.refresh())))
                .andExpect(status().isNoContent());

        refresh(tokens.refresh()).andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_stillWorks_whenAccountIsLockedByFailedLogins() throws Exception {
        String email = registeredUser();
        Tokens tokens = loginOk(email);

        for (int i = 0; i < 3; i++) {
            login(email, "wrongpass").andExpect(status().isUnauthorized());
        }

        refreshOk(tokens.refresh());
    }

    // ---------- helpers

    private record Tokens(String access, String refresh) {}

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }

    private String registeredUser() throws Exception {
        String email = uniqueEmail();
        register(email).andExpect(status().isCreated());
        return email;
    }

    private ResultActions register(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s","displayName":"Test User"}
                        """.formatted(email, PASSWORD)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)));
    }

    private Tokens loginOk(String email) throws Exception {
        String body = login(email, PASSWORD)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Tokens(JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.refreshToken"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(refreshBody(refreshToken)));
    }

    private Tokens refreshOk(String refreshToken) throws Exception {
        String body = refresh(refreshToken)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Tokens(JsonPath.read(body, "$.accessToken"), JsonPath.read(body, "$.refreshToken"));
    }

    private String refreshBody(String refreshToken) {
        return """
                {"refreshToken":"%s"}
                """.formatted(refreshToken);
    }

    private String adminToken() throws Exception {
        String email = registeredUser();
        jdbc.update("insert into user_roles (user_id, role) select id, 'ADMIN' from users where email = ?", email);
        return loginOk(email).access();
    }

    private UUID userId(String email) {
        return jdbc.queryForObject("select id from users where email = ?", UUID.class, email);
    }

}
