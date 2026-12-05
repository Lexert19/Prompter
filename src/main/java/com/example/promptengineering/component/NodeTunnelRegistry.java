package com.example.promptengineering.component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class NodeTunnelRegistry {

    private final ObjectMapper objectMapper;

    private final Map<UUID, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<String>> pending =
            new ConcurrentHashMap<>();

    public void register(UUID nodeId, WebSocketSession session) {
        sessions.put(nodeId, session);
    }

    public boolean unregister(UUID nodeId, WebSocketSession session) {
        return sessions.remove(nodeId, session);
    }

    public boolean isOnline(UUID nodeId) {
        WebSocketSession session = sessions.get(nodeId);
        return session != null && session.isOpen();
    }

    public CompletableFuture<String> sendRequest(
            UUID nodeId,
            Map<String, Object> payload) {

        WebSocketSession session = sessions.get(nodeId);
        if (session == null || !session.isOpen()) {
            throw new IllegalStateException("Node offline");
        }

        String correlationId = UUID.randomUUID().toString();
        Map<String, Object> message = new HashMap<>(payload);
        message.put("correlationId", correlationId);

        CompletableFuture<String> future = new CompletableFuture<>();
        pending.put(correlationId, future);

        try {
            String json = objectMapper.writeValueAsString(message);

            synchronized (session) {
                if (!session.isOpen()) {
                    throw new IllegalStateException("Node disconnected");
                }
                session.sendMessage(new TextMessage(json));
            }
        } catch (JsonProcessingException e) {
            pending.remove(correlationId, future);
            future.completeExceptionally(e);
        } catch (IOException | RuntimeException e) {
            pending.remove(correlationId, future);
            future.completeExceptionally(e);
        }

        future.orTimeout(60, TimeUnit.SECONDS)
                .whenComplete((result, error) -> pending.remove(correlationId, future));

        return future;
    }

    public void handleResponse(String correlationId, String result) {
        CompletableFuture<String> future = pending.remove(correlationId);
        if (future != null) {
            future.complete(result);
        }
    }
}
