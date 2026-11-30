package com.fundraise.engine.integration;

import com.fundraise.engine.entity.Company;
import com.fundraise.engine.entity.User;
import com.fundraise.engine.repository.CompanyRepository;
import com.fundraise.engine.repository.UserRepository;
import com.fundraise.engine.security.JwtUtil;
import com.fundraise.engine.service.CompanyService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class CompanyAuthorizationTest {

    @Autowired private CompanyService companyService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private JwtUtil jwtUtil;

    @LocalServerPort private int port;

    private final HttpClient http = HttpClient.newHttpClient();

    private User owner;
    private User otherFounder;
    private User admin;
    private Company ownerCompany;

    @BeforeAll
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        owner = userRepository.save(User.builder()
                .name("Owner " + suffix).email("owner-" + suffix + "@test.com")
                .password("encoded-password").role(User.Role.FOUNDER).verified(true).build());
        otherFounder = userRepository.save(User.builder()
                .name("Other " + suffix).email("other-" + suffix + "@test.com")
                .password("encoded-password").role(User.Role.FOUNDER).verified(true).build());
        admin = userRepository.save(User.builder()
                .name("Admin " + suffix).email("admin-" + suffix + "@test.com")
                .password("encoded-password").role(User.Role.ADMIN).verified(true).build());

        ownerCompany = companyRepository.save(Company.builder()
                .name("Owned Corp " + suffix)
                .incorporationDate(LocalDate.of(2024, 1, 1))
                .dpiitStatus(Company.DpiitStatus.RECOGNIZED)
                .owner(owner)
                .build());
    }

    @Test
    void ownerCanAccessOwnCompany() {
        assertEquals(ownerCompany.getId(),
                companyService.requireAccess(ownerCompany.getId(), owner).getId());
    }

    @Test
    void otherFounderCannotAccessCompany() {
        assertThrows(AccessDeniedException.class,
                () -> companyService.requireAccess(ownerCompany.getId(), otherFounder));
    }

    @Test
    void adminCanAccessAnyCompany() {
        assertEquals(ownerCompany.getId(),
                companyService.requireAccess(ownerCompany.getId(), admin).getId());
    }

    @Test
    void companyEndpointReturnsForbiddenForAnotherUser() throws Exception {
        HttpResponse<String> response = get("/api/companies/" + ownerCompany.getId(), otherFounder);

        assertEquals(403, response.statusCode());
    }

    @Test
    void companyEndpointReturnsOwnerViewWithoutSecrets() throws Exception {
        HttpResponse<String> response = get("/api/companies/" + ownerCompany.getId(), owner);

        assertEquals(200, response.statusCode());
        String body = response.body();
        assertTrue(body.contains(ownerCompany.getId().toString()));
        assertFalse(body.contains("\"owner\""), "owner object must not be serialized");
        assertFalse(body.contains("encoded-password"), "password must not be serialized");
    }

    @Test
    void adminEndpointsAreForbiddenForFounders() throws Exception {
        HttpResponse<String> response = get("/api/admin/stats", owner);

        assertEquals(403, response.statusCode());
    }

    private HttpResponse<String> get(String path, User user) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Authorization", "Bearer "
                        + jwtUtil.generateToken(user.getEmail(), user.getRole().name()))
                .GET()
                .build();
        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
