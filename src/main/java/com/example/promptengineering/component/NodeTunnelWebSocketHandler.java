package com.example.promptengineering.component;

import com.example.promptengineering.entity.HostedNode;
import com.example.promptengineering.repository.HostedNodeRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NodeTunnelWebSocketHandler extends TextWebSocketHandler {

    private static final String NODE_ID_ATTRIBUTE = "nodeId";

    private final NodeTunnelRegistry registry;
    private final HostedNodeRepository nodeRepo;
    private final ObjectMapper objectMapper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        UUID nodeId;
        try {
            String path = session.getUri().getPath();
            nodeId = UUID.fromString(path.substring(path.lastIndexOf('/') + 1));
        } catch (Exception e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }

        String authorization = session.getHandshakeHeaders().getFirst("Authorization");
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }

        String token = authorization.substring("Bearer ".length());

        HostedNode node = nodeRepo.findByAuthToken(token).orElse(null);
        if (node == null || !node.getId().equals(nodeId)) {
            session.close(CloseStatus.NOT_ACCEPTABLE);
            return;
        }

        session.getAttributes().put(NODE_ID_ATTRIBUTE, nodeId);
        registry.register(nodeId, session);

        node.setStatus(HostedNode.Status.ONLINE);
        node.setLastHeartbeat(java.time.Instant.now());
        nodeRepo.save(node);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode json = objectMapper.readTree(message.getPayload());
            JsonNode correlationId = json.get("correlationId");
            JsonNode result = json.get("result");

            if (correlationId == null || result == null) {
                return;
            }

            registry.handleResponse(correlationId.asText(), result.asText());
        } catch (Exception ignored) {
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object value = session.getAttributes().get(NODE_ID_ATTRIBUTE);
        if (!(value instanceof UUID nodeId)) {
            return;
        }

        if (registry.unregister(nodeId, session)) {
            nodeRepo.findById(nodeId).ifPresent(node -> {
                node.setStatus(HostedNode.Status.OFFLINE);
                nodeRepo.save(node);
            });
        }
    }
}
