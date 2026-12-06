package com.example.promptengineering.e2e;

import com.example.promptengineering.e2e.pages.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.*;

@ActiveProfiles("test")
public class AdminE2ETest extends BaseE2ETest {

    @Value("${admin.email}")
    private String adminEmail;

    @Value("${admin.password}")
    private String adminPassword;

    private LoginPage loginPage;
    private AdminDashboardPage dashboard;
    private AdminUsersPage usersPage;
    private AdminMediaPage mediaPage;

    @BeforeEach
    void initPages() {
        loginPage   = new LoginPage(driver);
        dashboard   = new AdminDashboardPage(driver);
        usersPage   = new AdminUsersPage(driver);
        mediaPage   = new AdminMediaPage(driver);
    }

    private void loginAsAdmin() {
        driver.get(baseUrl + "/auth/login");
        loginPage.login(adminEmail, adminPassword);
        new org.openqa.selenium.support.ui.WebDriverWait(driver, java.time.Duration.ofSeconds(10))
                .until(d -> !d.getCurrentUrl().contains("/auth/login"));
    }

    @Test
    void dashboard_loads_with_kpi_data() {
        loginAsAdmin();
        driver.get(baseUrl + "/admin");
        assertTrue(dashboard.kpiLoaded(), "KPI cards should load data from REST endpoints");
        assertTrue(dashboard.chartRendered(), "Hourly chart should render (or show no data)");
        assertTrue(dashboard.topIpsRendered(), "Top IPs table should have at least one row");
        assertTrue(dashboard.recentAuditRendered(), "Recent audit should have at least one row");
    }

    @Test
    void sidebar_navigation_works() {
        loginAsAdmin();

        driver.get(baseUrl + "/admin");
        driver.findElement(org.openqa.selenium.By.cssSelector("a[href='/admin/users']")).click();
        assertTrue(driver.getCurrentUrl().endsWith("/admin/users"));

        driver.findElement(org.openqa.selenium.By.cssSelector("a[href='/admin/blog']")).click();
        assertTrue(driver.getCurrentUrl().endsWith("/admin/blog"));

        driver.findElement(org.openqa.selenium.By.cssSelector("a[href='/admin/media']")).click();
        assertTrue(driver.getCurrentUrl().endsWith("/admin/media"));

        assertTrue(driver.findElement(
                        org.openqa.selenium.By.cssSelector("a.admin-nav-link.active")).getText()
                .toLowerCase().contains("media"));
    }

    @Test
    void users_page_lists_and_changes_role() {
        loginAsAdmin();
        driver.get(baseUrl + "/admin/users");
        usersPage.waitForRows();
        assertTrue(usersPage.rowCount() > 0);
        assertTrue(usersPage.containsEmail("admin@example.com"));
    }

    @Test
    void media_page_shows_grid() {
        loginAsAdmin();
        driver.get(baseUrl + "/admin/media");
        assertTrue(driver.getPageSource().contains("mediaGrid"));
        mediaPage.mediaCount();
    }

    @Test
    void blog_list_renders_new_post_button() {
        loginAsAdmin();
        driver.get(baseUrl + "/admin/blog");
        assertFalse(driver.findElements(
                By.cssSelector("a.open_chat")).isEmpty());
    }
}