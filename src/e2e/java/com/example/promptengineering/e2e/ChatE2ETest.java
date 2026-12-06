    package com.example.promptengineering.e2e;

    import com.example.promptengineering.e2e.pages.ChatPage;
    import com.example.promptengineering.e2e.pages.LoginPage;
    import com.github.tomakehurst.wiremock.WireMockServer;
    import com.github.tomakehurst.wiremock.client.WireMock;
    import org.junit.jupiter.api.*;
    import org.openqa.selenium.support.ui.WebDriverWait;
    import org.springframework.beans.factory.annotation.Value;
    import org.springframework.http.MediaType;
    import org.springframework.test.context.ActiveProfiles;

    import java.time.Duration;

    import static com.github.tomakehurst.wiremock.client.WireMock.*;
    import static org.junit.jupiter.api.Assertions.assertTrue;

    @ActiveProfiles("test")
    public class ChatE2ETest extends BaseE2ETest {

        private static WireMockServer wireMockServer;

        @Value("${admin.email}")
        private String adminEmail;

        @Value("${admin.password}")
        private String adminPassword;

        private LoginPage loginPage;
        private ChatPage chatPage;

        @BeforeAll
        static void startWireMock() {
            wireMockServer = new WireMockServer(8089);
            wireMockServer.start();
            WireMock.configureFor("localhost", 8089);
        }

        @AfterAll
        static void stopWireMock() {
            wireMockServer.stop();
        }

        @BeforeEach
        void initPages() {
            loginPage = new LoginPage(driver);
            chatPage = new ChatPage(driver);
        }

        private void loginAsAdmin() {
            driver.get(baseUrl + "/auth/login");
            loginPage.login(adminEmail, adminPassword);
            new WebDriverWait(driver, Duration.ofSeconds(10))
                    .until(d -> !d.getCurrentUrl().contains("/auth/login"));
        }

        @Test
        @Disabled
        void sendMessageWithGeminiModel() {
            stubFor(post(urlEqualTo("/client/chat"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", MediaType.TEXT_EVENT_STREAM_VALUE)
                            .withBody("data: {\"choices\":[{\"delta\":{\"content\":\"Mock response\"}}]}\n\ndata: [DONE]\n\n")));

            loginAsAdmin();
            driver.get(baseUrl + "/chat");
            chatPage.waitForLoaded();

            chatPage.openSettings();
            chatPage.selectModel("Gemini 3 Flash");
            chatPage.enableSharedKeys();

            chatPage.sendMessage("Hello, AI!");

            String lastMessage = chatPage.getLastMessageText();
            assertTrue(lastMessage.contains("Mock response"),
                    "Expected mock response, got: " + lastMessage);
        }
    }