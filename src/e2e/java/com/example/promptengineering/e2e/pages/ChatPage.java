package com.example.promptengineering.e2e.pages;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.FindBy;
import org.openqa.selenium.support.PageFactory;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import java.time.Duration;

public class ChatPage {
    private final WebDriver driver;
    private final WebDriverWait wait;

    @FindBy(id = "input")
    private WebElement messageInput;

    @FindBy(id = "send-button")
    private WebElement sendButton;

    @FindBy(id = "chatMessages")
    private WebElement chatMessages;

    @FindBy(id = "chatSettings")
    private WebElement chatSettingsPanel;

    @FindBy(css = ".button-panel button[data-panel='chatSettings']")
    private WebElement settingsButton;

    @FindBy(id = "modelSelectorBtn")
    private WebElement modelSelectorButton;

    @FindBy(id = "useSharedKeys")
    private WebElement useSharedKeysCheckbox;

    public ChatPage(WebDriver driver) {
        this.driver = driver;
        this.wait = new WebDriverWait(driver, Duration.ofSeconds(10));
        PageFactory.initElements(driver, this);
    }

    public void waitForLoaded() {
        wait.until(ExpectedConditions.visibilityOf(chatMessages));
        wait.until(ExpectedConditions.visibilityOf(settingsButton));
    }

    public void openSettings() {
        wait.until(ExpectedConditions.visibilityOf(chatSettingsPanel));
        String cls = chatSettingsPanel.getAttribute("class");
        if (cls == null || !cls.contains("active")) {
            wait.until(ExpectedConditions.elementToBeClickable(settingsButton)).click();
            wait.until(ExpectedConditions.visibilityOf(chatSettingsPanel));
        }
    }

    public void selectModel(String modelName) {
        wait.until(ExpectedConditions.elementToBeClickable(modelSelectorButton)).click();
        By modelOption = By.xpath(
                "//div[contains(@class,'model-item-selectable') and .//span[contains(text(),'"
                        + modelName + "')]]");
        wait.until(ExpectedConditions.elementToBeClickable(modelOption)).click();
    }

    public void enableSharedKeys() {
        wait.until(ExpectedConditions.elementToBeClickable(useSharedKeysCheckbox));
        if (!useSharedKeysCheckbox.isSelected()) {
            useSharedKeysCheckbox.click();
        }
    }

    public void sendMessage(String message) {
        wait.until(ExpectedConditions.visibilityOf(messageInput)).sendKeys(message);
        sendButton.click();
    }

    public String getLastMessageText() {
        wait.until(ExpectedConditions.numberOfElementsToBeMoreThan(
                By.cssSelector("#chatMessages .message"), 0));
        wait.until(d -> {
            var msgs = chatMessages.findElements(By.cssSelector(".message"));
            if (msgs.isEmpty()) return false;
            return !msgs.get(msgs.size() - 1).getText().trim().isEmpty();
        });
        var msgs = chatMessages.findElements(By.cssSelector(".message"));
        return msgs.get(msgs.size() - 1).getText();
    }
}