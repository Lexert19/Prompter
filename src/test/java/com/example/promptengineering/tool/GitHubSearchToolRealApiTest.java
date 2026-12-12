package com.example.promptengineering.tool;

import com.example.promptengineering.BaseIntegrationTest;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.exception.ValidationException;
import com.example.promptengineering.model.AppRole;
import com.example.promptengineering.repository.UserRepository;
import com.example.promptengineering.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class GitHubSearchToolRealApiTest extends BaseIntegrationTest {

    @Value("${github.api.key:}")
    private String githubToken;

    @Autowired
    private GitHubSearchTool tool;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void requireToken() {
        assumeTrue(githubToken != null && !githubToken.isBlank(),
                "Skipping real GitHub API tests: set GITHUB_TOKEN env var "
                        + "or github.api.key in application.properties");
    }

    @Test
    void searchesRepositoriesWithRealGitHubApi() throws Exception {
        User u = createUserWithGitHubToken();
        String json = tool.execute(
                Map.of("query", "spring boot", "type", "repositories", "max_results", 3), u);
        assertThat(json)
                .contains("\"query\":\"spring boot\"")
                .contains("\"type\":\"repositories\"")
                .contains("\"results\":[")
                .contains("\"name\":\"")
                .contains("\"url\":\"https://github.com/");
    }

    @Test
    void codeSearchWorksWithRealToken() throws Exception {
        User u = createUserWithGitHubToken();
        String json = tool.execute(
                Map.of("query", "class Main language:java", "type", "code", "max_results", 2), u);
        assertThat(json)
                .contains("\"type\":\"code\"")
                .contains("\"results\":[");
        assertThat(json).doesNotContain("requires a GITHUB token");
    }

    private User createUserWithGitHubToken() throws ValidationException {
        String email = "real-gh-" + UUID.randomUUID() + "@example.com";
        User u = userService.createUser(email, "password", List.of(AppRole.USER));
        userService.appendKeyToMap(u, "GITHUB", githubToken);
        return u;
    }
}