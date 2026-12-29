package com.foodwise.backend;

import com.foodwise.backend.entity.Organization;
import com.foodwise.backend.entity.OrganizationType;
import com.foodwise.backend.entity.User;
import com.foodwise.backend.repository.OrganizationRepository;
import com.foodwise.backend.repository.UserRepository;
import com.foodwise.backend.service.JwtService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(AuthIntegrationTest.ProtectedTestEndpointConfig.class)
class AuthIntegrationTest {

    @TestConfiguration
    static class ProtectedTestEndpointConfig {
        @Bean
        ProtectedTestController protectedTestController() {
            return new ProtectedTestController();
        }
    }

    @RestController
    static class ProtectedTestController {
        @GetMapping("/api/test/protected")
        Map<String, Object> protectedEndpoint(Authentication authentication) {
            return Map.of("userId", authentication.getPrincipal());
        }
    }

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .apply(springSecurity())
                .build();
        userRepository.deleteAll();
        organizationRepository.deleteAll();
    }

    @Test
    void register_success_createsOrganizationAndUserAtomicallyWithoutJwt() throws Exception {
        String payload = """
                {
                  "fullName": "  Rahul Kumar  ",
                  "email": "  Rahul@Example.COM  ",
                  "password": "StrongPass123",
                  "organization": {
                    "organizationName": "Rahul Catering Services",
                    "organizationType": "CATERING",
                    "addressLine": "12, Main Market",
                    "city": "New Delhi",
                    "state": "   ",
                    "postalCode": "",
                    "country": " in "
                  }
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Account created successfully"))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andExpect(jsonPath("$.data.fullName").value("Rahul Kumar"))
                .andExpect(jsonPath("$.data.email").value("rahul@example.com"))
                .andExpect(jsonPath("$.data.organization.id").isNumber())
                .andExpect(jsonPath("$.data.organization.organizationName").value("Rahul Catering Services"))
                .andExpect(jsonPath("$.data.organization.organizationType").value("CATERING"))
                .andExpect(jsonPath("$.data.organization.addressLine").value("12, Main Market"))
                .andExpect(jsonPath("$.data.organization.city").value("New Delhi"))
                .andExpect(jsonPath("$.data.organization.state").doesNotExist())
                .andExpect(jsonPath("$.data.organization.postalCode").doesNotExist())
                .andExpect(jsonPath("$.data.organization.country").value("IN"))
                .andExpect(jsonPath("$.data.createdAt").isString())
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andReturn();

        String body = result.getResponse().getContentAsString();
        assertThat(body).doesNotContain("password");
        assertThat(body).doesNotContain("passwordHash");
        assertThat(body).doesNotContain("accessToken");

        User savedUser = userRepository.findByEmail("rahul@example.com").orElseThrow();
        assertThat(savedUser.getPasswordHash()).isNotEqualTo("StrongPass123");
        assertThat(passwordEncoder.matches("StrongPass123", savedUser.getPasswordHash())).isTrue();

        Organization savedOrg = organizationRepository.findById(savedUser.getOrganization().getId()).orElseThrow();
        assertThat(savedOrg.getOrganizationType()).isEqualTo(OrganizationType.CATERING);
        assertThat(savedOrg.getState()).isNull();
        assertThat(savedOrg.getPostalCode()).isNull();
    }

    @Test
    void register_duplicateEmail_returns409Conflict() throws Exception {
        registerSampleUser("rahul@example.com", "StrongPass123");

        String duplicatePayload = """
                {
                  "fullName": "Another User",
                  "email": "  RAHUL@EXAMPLE.COM  ",
                  "password": "AnotherPass123",
                  "organization": {
                    "organizationName": "Another Org",
                    "organizationType": "RESTAURANT",
                    "addressLine": "45, Park Street",
                    "city": "Mumbai",
                    "country": "IN"
                  }
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicatePayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Email is already registered"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void register_invalidData_returns400WithFieldErrors() throws Exception {
        String invalidPayload = """
                {
                  "fullName": " A ",
                  "email": "not-an-email",
                  "password": "short",
                  "organization": {
                    "organizationName": "X",
                    "organizationType": "RESTAURANT",
                    "addressLine": "ab",
                    "city": "a",
                    "country": "ZZ"
                  }
                }
                """;

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPayload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.errors.fullName").isString())
                .andExpect(jsonPath("$.errors.email").isString())
                .andExpect(jsonPath("$.errors.password").isString())
                .andExpect(jsonPath("$.errors['organization.organizationName']").isString())
                .andExpect(jsonPath("$.errors['organization.addressLine']").isString())
                .andExpect(jsonPath("$.errors['organization.city']").isString())
                .andExpect(jsonPath("$.errors['organization.country']").isString());
    }

    @Test
    void register_passwordOver72Utf8Bytes_returns400() throws Exception {
        // 37 2-byte UTF-8 characters = 74 bytes (> 72 bytes)
        String longUtf8Password = "\u00e9".repeat(37);
        String payload = """
                {
                  "fullName": "Rahul Kumar",
                  "email": "utf8test@example.com",
                  "password": "%s",
                  "organization": {
                    "organizationName": "Rahul Catering Services",
                    "organizationType": "CATERING",
                    "addressLine": "12, Main Market",
                    "city": "New Delhi",
                    "country": "IN"
                  }
                }
                """.formatted(longUtf8Password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors.password").isString());
    }

    @Test
    void register_unsupportedMediaType_returns415() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("plain text"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Unsupported media type"));
    }

    @Test
    void login_success_returnsValidHs256JwtAndUserSummary() throws Exception {
        registerSampleUser("rahul@example.com", "StrongPass123");
        User savedUser = userRepository.findWithOrganizationByEmail("rahul@example.com").orElseThrow();

        String loginPayload = """
                {
                  "email": "  RAHUL@EXAMPLE.COM ",
                  "password": "StrongPass123"
                }
                """;

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Login successful"))
                .andExpect(jsonPath("$.data.accessToken").isString())
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(3600))
                .andExpect(jsonPath("$.data.user.id").value(savedUser.getId()))
                .andExpect(jsonPath("$.data.user.fullName").value("Rahul Kumar"))
                .andExpect(jsonPath("$.data.user.email").value("rahul@example.com"))
                .andExpect(jsonPath("$.data.user.organizationId").value(savedUser.getOrganization().getId()))
                .andExpect(jsonPath("$.data.user.organizationName").value(savedUser.getOrganization().getOrganizationName()))
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        String token = root.path("data").path("accessToken").asString();

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        var jws = Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
        assertThat(jws.getHeader().getAlgorithm()).isEqualTo("HS256");

        Claims claims = jws.getPayload();
        assertThat(claims.getSubject()).isEqualTo(String.valueOf(savedUser.getId()));
        assertThat(claims.getIssuedAt()).isNotNull();
        assertThat(claims.getExpiration()).isNotNull();
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(3600_000L);
        assertThat(claims).doesNotContainKeys("password", "passwordHash", "email");
    }

    @Test
    void login_passwordIsNeverTrimmed() throws Exception {
        registerSampleUser("spacepass@example.com", "  PassWithSpaces1  ");

        // Exact password with leading/trailing spaces succeeds
        String exactLogin = """
                {
                  "email": "spacepass@example.com",
                  "password": "  PassWithSpaces1  "
                }
                """;
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exactLogin))
                .andExpect(status().isOk());

        // Trimmed password fails
        String trimmedLogin = """
                {
                  "email": "spacepass@example.com",
                  "password": "PassWithSpaces1"
                }
                """;
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(trimmedLogin))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void login_invalidCredentials_returnsGeneric401() throws Exception {
        registerSampleUser("rahul@example.com", "StrongPass123");

        String wrongPassword = """
                {
                  "email": "rahul@example.com",
                  "password": "WrongPassword"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongPassword))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.errors").doesNotExist());

        String nonexistentEmail = """
                {
                  "email": "nobody@example.com",
                  "password": "StrongPass123"
                }
                """;

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonexistentEmail))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid email or password"))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void protectedEndpoint_withValidJwt_succeeds() throws Exception {
        registerSampleUser("rahul@example.com", "StrongPass123");
        User savedUser = userRepository.findByEmail("rahul@example.com").orElseThrow();
        String token = jwtService.generateToken(savedUser.getId());

        mockMvc.perform(get("/api/test/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(savedUser.getId()));
    }

    @Test
    void protectedEndpoint_withoutJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/test/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").doesNotExist())
                .andExpect(jsonPath("$.errors").doesNotExist());
    }

    @Test
    void protectedEndpoint_withExpiredJwt_returns401() throws Exception {
        registerSampleUser("rahul@example.com", "StrongPass123");
        User savedUser = userRepository.findByEmail("rahul@example.com").orElseThrow();

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Instant past = Instant.now().minusSeconds(120);
        String expiredToken = Jwts.builder()
                .subject(String.valueOf(savedUser.getId()))
                .issuedAt(Date.from(past.minusSeconds(3600)))
                .expiration(Date.from(past))
                .signWith(key, Jwts.SIG.HS256)
                .compact();

        mockMvc.perform(get("/api/test/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Authentication token has expired"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    void protectedEndpoint_withInvalidJwt_returns401() throws Exception {
        mockMvc.perform(get("/api/test/protected")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Invalid authentication token"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    private void registerSampleUser(String email, String password) throws Exception {
        String payload = """
                {
                  "fullName": "Rahul Kumar",
                  "email": "%s",
                  "password": "%s",
                  "organization": {
                    "organizationName": "Rahul Catering Services",
                    "organizationType": "CATERING",
                    "addressLine": "12, Main Market",
                    "city": "New Delhi",
                    "state": "Delhi",
                    "postalCode": "110001",
                    "country": "IN"
                  }
                }
                """.formatted(email, password);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated());
    }
}
