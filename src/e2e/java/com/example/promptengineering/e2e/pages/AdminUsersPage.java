package com.example.promptengineering.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

public class AdminUsersPage {
    private final WebDriver driver;
    private final WebDriverWait wait;

    @FindBy(css = "table.admin-table tbody")
    private WebElement usersBody;

    public AdminUsersPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        PageFactory.initElements(driver, this);
    }

    public void waitForRows() {
        wait.until(ExpectedConditions.visibilityOf(usersBody));
        wait.until(d -> !usersBody.findElements(By.tagName("tr")).isEmpty());
    }

    public int rowCount() {
        return usersBody.findElements(By.tagName("tr")).size();
    }

    public boolean containsEmail(String email) {
        return usersBody.getText().contains(email);
    }

    public void changeRoleFor(String email, String newRole) {
        WebElement row = rowFor(email);
        WebElement select = row.findElement(By.name("role"));
        new org.openqa.selenium.support.ui.Select(select).selectByValue(newRole);
        row.findElement(By.cssSelector("button[type='submit']")).click();
        wait.until(ExpectedConditions.urlContains("/admin/users"));
    }

    public void deleteUser(String email) {
        WebElement row = rowFor(email);
        row.findElement(By.cssSelector(".btn-danger")).click();
        wait.until(ExpectedConditions.alertIsPresent());
        driver.switchTo().alert().accept();
        wait.until(ExpectedConditions.urlContains("/admin/users"));
    }

    private WebElement rowFor(String email) {
        return usersBody.findElement(By.xpath(
                ".//tr[td[contains(.,'" + email + "')]]"));
    }
}