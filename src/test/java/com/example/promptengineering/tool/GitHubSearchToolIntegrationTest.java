package com.example.promptengineering.tool;

import com.example.promptengineering.BaseIntegrationTest;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.repository.UserRepository;
import com.example.promptengineering.service.UserService;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.*;

class GitHubSearchToolIntegrationTest extends BaseIntegrationTest {

    static WireMockServer gh;

    @BeforeAll
    static void start() {
        gh = new WireMockServer(0);
        gh.start();
    }

    @AfterAll
    static void stop() {
        gh.stop();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("tools.github.base-url", () -> gh.baseUrl());
    }

    @Autowired
    GitHubSearchTool tool;

    @Autowired
    UserRepository userRepository;

    @Autowired
    UserService userService;

    @Autowired
    PasswordEncoder passwordEncoder;

    @BeforeEach
    void reset() {
        gh.resetAll();
    }

    @Test
    void searchesRepositoriesWithoutToken() throws Exception {
        gh.stubFor(get(urlPathEqualTo("/search/repositories"))
                .withQueryParam("q", equalTo("spring boot"))
                .willReturn(okJson("""
                    {"items":[{
                      "full_name":"spring-projects/spring-boot",
                      "html_url":"https://github.com/spring-projects/spring-boot",
                      "description":"Spring Boot",
                      "stargazers_count":72000,
                      "language":"Java"
                    }]}
                    """)));

        String out = tool.execute(Map.of("query", "spring boot"));

        assertThat(out)
                .contains("spring-projects/spring-boot")
                .contains("\"stars\":72000")
                .contains("\"language\":\"Java\"");

        gh.verify(getRequestedFor(urlPathEqualTo("/search/repositories"))
                .withoutHeader("Authorization")
                .withHeader("Accept", equalTo("application/vnd.github+json")));
    }

    @Test
    void usesUserTokenWhenPresent() throws Exception {
        User u = createUserWithKey("GITHUB", "ghp_test123");
        gh.stubFor(get(urlPathEqualTo("/search/repositories"))
                .willReturn(okJson("{\"items\":[]}")));

        tool.execute(Map.of("query", "x"), u);

        gh.verify(getRequestedFor(urlPathEqualTo("/search/repositories"))
                .withHeader("Authorization", equalTo("Bearer ghp_test123")));
    }

    @Test
    void codeSearchWithoutTokenFailsHelpfully() {
        var ex = catchThrowable(() -> tool.execute(Map.of("query", "x", "type", "code")));
        assertThat(ex).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("GITHUB token");
        gh.verify(0, getRequestedFor(urlPathEqualTo("/search/code")));
    }

    @Test
    void rateLimitGivesHelpfulError() {
        gh.stubFor(get(urlPathEqualTo("/search/repositories"))
                .willReturn(aResponse().withStatus(403).withBody("rate limit exceeded")));

        var ex = catchThrowable(() -> tool.execute(Map.of("query", "x")));
        assertThat(ex).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("rate limited")
                .hasMessageContaining("GITHUB token");
    }

    @Test
    void missingQueryThrows() {
        var ex = catchThrowable(() -> tool.execute(Map.of()));
        assertThat(ex).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("query");
    }

    @Test
    void issuesSearchReturnsRepoAndSnippet() throws Exception {
        gh.stubFor(get(urlPathEqualTo("/search/issues"))
                .willReturn(okJson("""
                    {"items":[{
                      "title":"NPE on startup",
                      "html_url":"https://github.com/foo/bar/issues/42",
                      "state":"open",
                      "body":"Stack trace follows..."
                    }]}
                    """)));

        String out = tool.execute(Map.of("query", "NPE", "type", "issues"));
        assertThat(out).contains("NPE on startup")
                .contains("\"repo\":\"foo/bar\"")
                .contains("Stack trace");
    }

    private User createUserWithKey(String provider, String key) throws Exception {
        String email = "gh-" + UUID.randomUUID() + "@example.com";
        User u = new User();
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode("password"));
        u = userRepository.save(u);
        userService.setUserKeys(u, Map.of(provider, key));
        return userRepository.save(u);
    }
}