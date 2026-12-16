package ku.restaurant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Lab 9 with a client id configured: forged / malformed Google tokens are rejected
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(locations = "classpath:test.properties",
        properties = "google.clientId=test-client.apps.googleusercontent.com")
class GoogleLoginTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void malformedGoogleTokenIsRejected() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credential\":\"not-a-real-token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Invalid Google token"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void missingCredentialIsValidated() throws Exception {
        mvc.perform(post("/api/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.credential").value("Credential is mandatory"));
    }
}
