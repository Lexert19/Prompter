package com.example.promptengineering.e2e;

import com.example.promptengineering.e2e.pages.AdminBlogEditPage;
import com.example.promptengineering.e2e.pages.AdminBlogListPage;
import com.example.promptengineering.e2e.pages.LoginPage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ActiveProfiles("test")
public class BlogE2ETest extends BaseE2ETest {
    private LoginPage loginPage;
    private AdminBlogListPage blogListPage;
    private AdminBlogEditPage blogEditPage;

    @Value("${admin.email}")
    private String adminEmail;

    @Value("${admin.password}")
    private String adminPassword;

    @BeforeEach
    void initPages() {
        loginPage = new LoginPage(driver);
        blogListPage = new AdminBlogListPage(driver);
        blogEditPage = new AdminBlogEditPage(driver);
    }
    private void loginAsAdmin() {
        driver.get(baseUrl + "/auth/login");
        loginPage.login(adminEmail, adminPassword);
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(d -> !d.getCurrentUrl().contains("/auth/login"));
    }

    private void waitForBlogList() {
        new WebDriverWait(driver, Duration.ofSeconds(10))
                .until(ExpectedConditions.urlContains("/admin/blog"));
    }

    @Test
    void fullPostLifecycle() {
        loginAsAdmin();

        driver.get(baseUrl + "/admin/blog");
        blogListPage.clickNewPost();
        String uniqueTitle = "Test E2E " + System.currentTimeMillis();
        blogEditPage.fillForm(uniqueTitle, String.valueOf(System.currentTimeMillis()),
                "Short description", "Post content");
        blogEditPage.submit();
        waitForBlogList();
        assertTrue(blogListPage.isPostPresent(uniqueTitle));

        blogListPage.clickEditForPost(uniqueTitle);
        String editedTitle = "Test E2E edited " + System.currentTimeMillis();
        blogEditPage.fillForm(editedTitle, String.valueOf(System.currentTimeMillis()),
                "Update short description", "New content");
        blogEditPage.submit();
        waitForBlogList();
        assertTrue(blogListPage.isPostPresent(editedTitle));
        assertFalse(blogListPage.isPostPresent(uniqueTitle));

        blogListPage.clickDeleteForPost(editedTitle);
        blogListPage.waitForPostAbsent(editedTitle);
        assertFalse(blogListPage.isPostPresent(editedTitle));
    }
}
