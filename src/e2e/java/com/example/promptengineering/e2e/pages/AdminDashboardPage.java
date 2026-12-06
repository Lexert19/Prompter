package com.example.promptengineering.e2e.pages;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

public class AdminDashboardPage {
    private final WebDriverWait wait;

    @FindBy(id = "stat-posts")   private WebElement statPosts;
    @FindBy(id = "stat-media")   private WebElement statMedia;
    @FindBy(id = "stat-audit")   private WebElement statAudit;
    @FindBy(id = "stat-keys")    private WebElement statKeys;
    @FindBy(id = "hourly-chart") private WebElement hourlyChart;
    @FindBy(id = "top-ips")      private WebElement topIps;
    @FindBy(id = "recent-audit") private WebElement recentAudit;

    public AdminDashboardPage(WebDriver driver) {
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        PageFactory.initElements(driver, this);
    }

    public boolean kpiLoaded() {
        wait.until(ExpectedConditions.visibilityOf(statPosts));
        wait.until(d -> !statPosts.getText().isBlank() && !statPosts.getText().equals("–"));
        wait.until(d -> !statMedia.getText().equals("–"));
        wait.until(d -> !statAudit.getText().equals("–"));
        wait.until(d -> !statKeys.getText().equals("–"));
        return true;
    }

    public int getPostCount() { return Integer.parseInt(statPosts.getText()); }
    public int getMediaCount() { return Integer.parseInt(statMedia.getText()); }
    public long getAuditCount() { return Long.parseLong(statAudit.getText()); }
    public int getKeyCount() { return Integer.parseInt(statKeys.getText()); }

    public boolean chartRendered() {
        wait.until(ExpectedConditions.visibilityOf(hourlyChart));
        return !hourlyChart.getText().contains("Failed");
    }

    public boolean topIpsRendered() {
        wait.until(ExpectedConditions.visibilityOf(topIps));
        return topIps.findElements(org.openqa.selenium.By.tagName("tr")).size() > 0;
    }

    public boolean recentAuditRendered() {
        wait.until(ExpectedConditions.visibilityOf(recentAudit));
        return recentAudit.findElements(org.openqa.selenium.By.tagName("tr")).size() > 0;
    }
}