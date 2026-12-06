package com.example.promptengineering.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.nio.file.Path;
import java.time.Duration;

public class AdminMediaPage {
    private final WebDriver driver;
    private final WebDriverWait wait;

    @FindBy(id = "uploadForm")  private WebElement uploadForm;
    @FindBy(id = "fileInput")   private WebElement fileInput;
    @FindBy(id = "mediaGrid")   private WebElement mediaGrid;

    public AdminMediaPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        PageFactory.initElements(driver, this);
    }

    public void uploadFile(Path file) {
        wait.until(ExpectedConditions.visibilityOf(fileInput));
        fileInput.sendKeys(file.toAbsolutePath().toString());
        uploadForm.findElement(By.cssSelector("button[type='submit']")).click();
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("mediaGrid")));
        wait.until(d -> !mediaGrid.findElements(By.className("media-item")).isEmpty());
    }

    public int mediaCount() {
        wait.until(ExpectedConditions.visibilityOf(mediaGrid));
        return mediaGrid.findElements(By.className("media-item")).size();
    }
}