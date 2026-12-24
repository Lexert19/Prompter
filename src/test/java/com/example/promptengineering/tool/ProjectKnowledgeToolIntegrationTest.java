package com.example.promptengineering.tool;

import com.example.promptengineering.BaseIntegrationTest;
import com.example.promptengineering.entity.Project;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.exception.ProjectNotFoundException;
import com.example.promptengineering.model.AppRole;
import com.example.promptengineering.repository.ProjectKnowledgeRepository;
import com.example.promptengineering.repository.ProjectKnowledgeRepository.PathValue;
import com.example.promptengineering.service.ChatSession;
import com.example.promptengineering.service.ProjectService;
import com.example.promptengineering.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProjectKnowledgeToolIntegrationTest extends BaseIntegrationTest {

    @Autowired ProjectKnowledgeTool tool;
    @Autowired ProjectKnowledgeRepository knowledgeRepository;
    @Autowired ProjectService projectService;
    @Autowired UserService userService;

    private User user1;
    private User user2;
    private Project project1;
    private Project project2;
    private ChatSession session1;

    @BeforeEach
    void setUp() throws Exception {
        user1 = userService.createUser(
                "pk-u1-" + UUID.randomUUID() + "@example.com",
                "password123", List.of(AppRole.USER));
        user2 = userService.createUser(
                "pk-u2-" + UUID.randomUUID() + "@example.com",
                "password123", List.of(AppRole.USER));

        project1 = projectService.createProject(user1, "p1-" + UUID.randomUUID());
        project2 = projectService.createProject(user2, "p2-" + UUID.randomUUID());

        session1 = sessionFor(user1, project1);
    }

    private ChatSession sessionFor(User user, Project project) {
        ChatSession s = new ChatSession(UUID.randomUUID(), user.getId());
        s.setProjectId(project.getId());
        return s;
    }

    private Map<String, Object> setArgs(String path, String value) {
        return Map.of("operation", "set", "path", path, "value", value);
    }

    private Map<String, Object> getArgs(String path) {
        return Map.of("operation", "get", "path", path);
    }

    private Map<String, Object> listArgs() {
        return Map.of("operation", "list");
    }

    private Map<String, Object> listArgs(String prefix) {
        return Map.of("operation", "list", "path", prefix);
    }

    private Map<String, Object> deleteArgs(String path) {
        return Map.of("operation", "delete", "path", path);
    }

    private Map<String, Object> searchArgs(String query) {
        return Map.of("operation", "search", "query", query);
    }

    @Test
    void set_thenGet_returnsValue() throws Exception {
        String out = tool.execute(setArgs("steps.check_voltage", "ok, next: sensor"),
                user1, session1);
        assertThat(out).contains("saved").contains("steps.check_voltage");

        Optional<String> stored = knowledgeRepository.findValue(project1.getId(),
                "steps.check_voltage");
        assertThat(stored).contains("ok, next: sensor");

        String got = tool.execute(getArgs("steps.check_voltage"), user1, session1);
        assertThat(got).isEqualTo("steps.check_voltage = ok, next: sensor");
    }

    @Test
    void set_overwritesExistingValue() throws Exception {
        tool.execute(setArgs("steps.test", "first"), user1, session1);
        tool.execute(setArgs("steps.test", "second"), user1, session1);

        assertThat(knowledgeRepository.findValue(project1.getId(), "steps.test"))
                .contains("second");
    }

    @Test
    void get_missingPath_returnsNotFoundMessage() throws Exception {
        String out = tool.execute(getArgs("no.such.key"), user1, session1);
        assertThat(out).startsWith("not found:");
    }

    @Test
    void list_returnsAllEntriesForProject() throws Exception {
        tool.execute(setArgs("steps.a", "1"), user1, session1);
        tool.execute(setArgs("steps.b", "2"), user1, session1);
        tool.execute(setArgs("class.communication", "send+no retry"), user1, session1);

        String out = tool.execute(listArgs(), user1, session1);
        assertThat(out)
                .contains("steps.a (1 chars)")
                .contains("steps.b (1 chars)")
                .contains("class.communication (13 chars)");
    }

    @Test
    void list_withPrefix_returnsOnlySubtree() throws Exception {
        tool.execute(setArgs("steps.a", "1"), user1, session1);
        tool.execute(setArgs("steps.b", "2"), user1, session1);
        tool.execute(setArgs("class.communication", "x"), user1, session1);

        String out = tool.execute(listArgs("steps"), user1, session1);
        assertThat(out)
                .contains("steps.a (1 chars)")
                .contains("steps.b (1 chars)")
                .doesNotContain("class.communication");
    }

    @Test
    void list_onEmptyProject_returnsEmptyMessage() throws Exception {
        String out = tool.execute(listArgs(), user1, session1);
        assertThat(out).startsWith("(empty:");
    }

    @Test
    void delete_removesSingleEntry() throws Exception {
        tool.execute(setArgs("steps.a", "1"), user1, session1);
        tool.execute(setArgs("steps.b", "2"), user1, session1);

        String out = tool.execute(deleteArgs("steps.a"), user1, session1);
        assertThat(out).contains("deleted 1 entry");

        assertThat(knowledgeRepository.findValue(project1.getId(), "steps.a")).isEmpty();
        assertThat(knowledgeRepository.findValue(project1.getId(), "steps.b")).contains("2");
    }

    @Test
    void delete_removesWholeSubtree() throws Exception {
        tool.execute(setArgs("steps.a", "1"), user1, session1);
        tool.execute(setArgs("steps.b.c", "2"), user1, session1);
        tool.execute(setArgs("steps.b.d", "3"), user1, session1);
        tool.execute(setArgs("class.x", "y"), user1, session1);

        String out = tool.execute(deleteArgs("steps"), user1, session1);
        assertThat(out).contains("deleted 3 entries");

        assertThat(knowledgeRepository.findAllForProject(project1.getId()))
                .extracting(PathValue::getPath)
                .containsExactly("class.x");
    }

    @Test
    void search_findsByValueSubstring_caseInsensitive() throws Exception {
        tool.execute(setArgs("steps.a", "everything is OK"), user1, session1);
        tool.execute(setArgs("steps.b", "sensor error"), user1, session1);
        tool.execute(setArgs("class.x", "communication without retry"), user1, session1);

        String out = tool.execute(searchArgs("EVERYTHING"), user1, session1);
        assertThat(out).contains("steps.a").contains("everything is OK");
        assertThat(out).doesNotContain("steps.b");
    }

    @Test
    void search_noMatches_returnsEmptyMessage() throws Exception {
        tool.execute(setArgs("steps.a", "abc"), user1, session1);
        String out = tool.execute(searchArgs("zzz-not-found"), user1, session1);
        assertThat(out).startsWith("(no matches");
    }

    @Test
    void path_isNormalized_lowercase_andIllegalCharsToUnderscore() throws Exception {
        tool.execute(setArgs("Steps.Check Voltage", "ok"), user1, session1);
        assertThat(knowledgeRepository.findValue(project1.getId(), "steps.check_voltage"))
                .contains("ok");
        String got = tool.execute(getArgs("STEPS.CHECK_VOLTAGE"), user1, session1);
        assertThat(got).contains("steps.check_voltage = ok");
    }

    @Test
    void set_emptyPath_throws() {
        assertThatThrownBy(() -> tool.execute(setArgs("", "x"), user1, session1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("non-empty 'path'");
    }

    @Test
    void set_valueTooLong_throws() {
        String big = "a".repeat(20_001);
        assertThatThrownBy(() -> tool.execute(setArgs("steps.big", big), user1, session1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("too long");
    }

    @Test
    void unknownOperation_throws() {
        assertThatThrownBy(() -> tool.execute(Map.of("operation", "rename"), user1, session1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown operation");
    }

    @Test
    void tool_withoutProjectInSession_throwsClearError() {
        ChatSession noProject = new ChatSession(UUID.randomUUID(), user1.getId());
        assertThatThrownBy(() -> tool.execute(setArgs("steps.a", "1"), user1, noProject))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no project");
    }

    @Test
    void tool_withoutUser_throws() {
        assertThatThrownBy(() -> tool.execute(setArgs("steps.a", "1"), null, session1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not found or not owned by user");
    }

    @Test
    void tool_projectOwnedByAnotherUser_throws() {
        assertThatThrownBy(() -> tool.execute(setArgs("steps.a", "1"), user2, session1))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not found or not owned by user");
    }


    @Test
    void data_isIsolatedBetweenProjects() throws Exception {
        tool.execute(setArgs("steps.a", "proj1"), user1, session1);
        ChatSession session2 = sessionFor(user2, project2);
        tool.execute(setArgs("steps.a", "proj2"), user2, session2);

        String got1 = tool.execute(getArgs("steps.a"), user1, session1);
        String got2 = tool.execute(getArgs("steps.a"), user2, session2);
        assertThat(got1).contains("proj1").doesNotContain("proj2");
        assertThat(got2).contains("proj2").doesNotContain("proj1");
    }
}