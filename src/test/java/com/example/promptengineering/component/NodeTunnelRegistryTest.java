package com.example.promptengineering.component;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class NodeTunnelRegistryTest {

    private NodeTunnelRegistry registry;
    private WebSocketSession mockSession;
    private final UUID nodeId = UUID.randomUUID();
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        registry = new NodeTunnelRegistry(objectMapper);
        mockSession = mock(WebSocketSession.class);
        when(mockSession.isOpen()).thenReturn(true);
        when(mockSession.getId()).thenReturn("mock-session-1");
    }

    @Test
    void shouldSendRequestAndCompleteFutureOnResponse() throws Exception {
        registry.register(nodeId, mockSession);
        CompletableFuture<String> future = registry.sendRequest(nodeId, Map.of("test", "payload"));

        ArgumentCaptor<TextMessage> messageCaptor = ArgumentCaptor.forClass(TextMessage.class);
        verify(mockSession, timeout(1000)).sendMessage(messageCaptor.capture());

        String json = messageCaptor.getValue().getPayload();
        String correlationId = objectMapper.readTree(json).get("correlationId").asText();

        registry.handleResponse(correlationId, "{\"result\":\"success\"}");

        assertThat(future).isCompleted();
        assertThat(future.join()).isEqualTo("{\"result\":\"success\"}");
    }

    @Test
    void shouldThrowExceptionWhenNodeOffline() {
        assertThatThrownBy(() -> registry.sendRequest(nodeId, Map.of("test", "payload")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Node offline");
    }

    @Test
    void shouldNotCompleteFutureWhenWrongCorrelationId() throws Exception {
        registry.register(nodeId, mockSession);
        CompletableFuture<String> future = registry.sendRequest(nodeId, Map.of("test", "payload"));

        registry.handleResponse("wrong-id", "data");

        assertThat(future).isNotDone();
    }
}