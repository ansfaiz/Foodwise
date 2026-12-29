package com.foodwise.backend;

import com.foodwise.backend.config.RateLimitFilter;
import com.foodwise.backend.entity.Organization;
import com.foodwise.backend.entity.OrganizationType;
import com.foodwise.backend.entity.User;
import com.foodwise.backend.repository.OrganizationRepository;
import com.foodwise.backend.repository.UserRepository;
import com.foodwise.backend.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.cors.allowed-origins=https://app.foodwise.example,http://localhost:5173",
        "app.rate-limit.enabled=true",
        "app.rate-limit.login-per-minute=2",
        "app.rate-limit.register-per-minute=2",
        "app.rate-limit.prediction-per-minute=2",
        "app.rate-limit.default-per-minute=100"
})
class DeploymentHardeningIntegrationTest {

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private RateLimitFilter rateLimitFilter;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        // Reset rate-limit buckets cleanly between test methods
        try {
            var method = RateLimitFilter.class.getDeclaredMethod("clearBuckets");
            method.setAccessible(true);
            method.invoke(rateLimitFilter);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Failed to reset rate limit buckets", ex);
        }
    }

    @Test
    void actuatorHealthIsPublicAndHidesDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void allowedCorsOriginPreflightSucceeds() throws Exception {
        mockMvc.perform(options("/api/dishes")
                        .header(HttpHeaders.ORIGIN, "https://app.foodwise.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "Authorization,Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.foodwise.example"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, org.hamcrest.Matchers.containsString("Authorization")));
    }

    @Test
    void disallowedCorsOriginIsRejected() throws Exception {
        mockMvc.perform(options("/api/dishes")
                        .header(HttpHeaders.ORIGIN, "https://evil.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }

    @Test
    void protectedEndpointRemainsProtectedWithAllowedOrigin() throws Exception {
        mockMvc.perform(get("/api/dishes")
                        .header(HttpHeaders.ORIGIN, "https://app.foodwise.example"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://app.foodwise.example"));
    }

    @Test
    void loginEndpointIsRateLimitedWithRetryAfter() throws Exception {
        String body = "{\"email\":\"nobody@example.com\",\"password\":\"wrongpass123\"}";
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void predictionRateLimitIsScopedPerAuthenticatedUser() throws Exception {
        User user1 = createUser("ratelimit1@example.com", "RL Org 1");
        User user2 = createUser("ratelimit2@example.com", "RL Org 2");
        String token1 = "Bearer " + jwtService.generateToken(user1.getId());
        String token2 = "Bearer " + jwtService.generateToken(user2.getId());

        // Event 999999 does not exist, so allowed requests return 404 without calling Gemini.
        mockMvc.perform(post("/api/events/999999/predictions").header(HttpHeaders.AUTHORIZATION, token1))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/events/999999/predictions").header(HttpHeaders.AUTHORIZATION, token1))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/events/999999/predictions").header(HttpHeaders.AUTHORIZATION, token1))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));

        // Second user has an independent bucket.
        mockMvc.perform(post("/api/events/999999/predictions").header(HttpHeaders.AUTHORIZATION, token2))
                .andExpect(status().isNotFound());
    }

    private User createUser(String email, String orgName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            Organization org = organizationRepository.save(Organization.builder()
                    .organizationName(orgName)
                    .organizationType(OrganizationType.CATERING)
                    .addressLine("123 Main St")
                    .city("Mumbai")
                    .country("IN")
                    .build());
            return userRepository.save(User.builder()
                    .organization(org)
                    .fullName("Rate Limit User")
                    .email(email)
                    .passwordHash(passwordEncoder.encode("StrongPass123!"))
                    .build());
        });
    }
}
