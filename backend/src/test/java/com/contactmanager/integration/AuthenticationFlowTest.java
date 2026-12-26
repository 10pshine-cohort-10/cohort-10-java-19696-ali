package com.contactmanager.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Registration, login, token handling, profile and password change - through the real security chain. */
class AuthenticationFlowTest extends AbstractIntegrationTest {

    @Test
    void protectedEndpointsRequireAValidToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerThenLoginWithEmail() throws Exception {
        String email = uniqueEmail();
        register(email);

        mockMvc.perform(login(email.toUpperCase(Locale.ROOT), PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email));
        mockMvc.perform(login(email, "WrongPassw0rd"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.message").value("Invalid email, phone number or password"));
    }

    @Test
    void registerWithPhoneOnlyThenLoginWithDifferentFormatting() throws Exception {
        String digits = String.valueOf(3_000_000_000L + ThreadLocalRandom.current().nextLong(999_999_999L));
        String prefix = digits.substring(0, 3);
        String rest = digits.substring(3);
        String body = "{\"firstName\":\"Sara\",\"lastName\":\"Ahmed\",\"phone\":\"+92 " + prefix + " " + rest
                + "\",\"password\":\"" + PASSWORD + "\"}";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.phone").value("+92" + digits));

        mockMvc.perform(login("+92-" + prefix + "-" + rest, PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void registeringTheSameEmailTwiceIsRejected() throws Exception {
        String email = uniqueEmail();
        register(email);

        String body = "{\"firstName\":\"Other\",\"lastName\":\"Person\",\"email\":\"" + email
                + "\",\"password\":\"" + PASSWORD + "\"}";
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void registrationNeedsAnEmailOrAPhoneNumber() throws Exception {
        String body = "{\"firstName\":\"Test\",\"lastName\":\"User\",\"password\":\"" + PASSWORD + "\"}";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Provide an email address or a phone number to register"));
    }

    @Test
    void weakPasswordsAreRejected() throws Exception {
        String body = "{\"firstName\":\"Test\",\"lastName\":\"User\",\"email\":\"" + uniqueEmail()
                + "\",\"password\":\"short\"}";

        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").exists());
    }

    @Test
    void profileAndPasswordChange() throws Exception {
        String email = uniqueEmail();
        String token = register(email);

        mockMvc.perform(get("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.firstName").value("Test"));

        mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"Wrong1234\",\"newPassword\":\"NewPassw0rd\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Current password is incorrect"));

        mockMvc.perform(put("/api/users/me/password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"NewPassw0rd\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(login(email, PASSWORD)).andExpect(status().isUnauthorized());
        mockMvc.perform(login(email, "NewPassw0rd")).andExpect(status().isOk());
    }
}
