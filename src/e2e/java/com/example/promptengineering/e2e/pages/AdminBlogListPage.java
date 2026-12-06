package com.example.promptengineering.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

public class AdminBlogListPage {
    private final WebDriver driver;
    private final WebDriverWait wait;

    @FindBy(css = "a.open_chat")
    private WebElement newPostLink;

    @FindBy(id = "posts-table-body")
    private WebElement tableBody;

    public AdminBlogListPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        PageFactory.initElements(driver, this);
    }

    public void clickNewPost() {
        wait.until(ExpectedConditions.elementToBeClickable(newPostLink)).click();
    }

    public boolean isPostPresent(String title) {
        wait.until(ExpectedConditions.visibilityOf(tableBody));
        wait.until(d -> !tableBody.findElements(By.tagName("tr")).isEmpty());
        return tableBody.findElements(By.tagName("tr")).stream()
                .anyMatch(r -> r.getText().contains(title));
    }

    public void clickEditForPost(String title) {
        rowFor(title).findElement(By.cssSelector("a.btn-small")).click();
    }



    public void clickDeleteForPost(String title) {
        rowFor(title).findElement(By.cssSelector(".delete-post-btn")).click();
        wait.until(ExpectedConditions.alertIsPresent());
        driver.switchTo().alert().accept();
    }

    public void waitForPostAbsent(String title) {
        wait.until(d -> tableBody.findElements(By.tagName("tr")).stream()
                .noneMatch(r -> r.getText().contains(title)));
    }

    private WebElement rowFor(String title) {
        return tableBody.findElement(By.xpath(
                ".//tr[td[contains(normalize-space(.),'" + title + "')]]"));
    }
}