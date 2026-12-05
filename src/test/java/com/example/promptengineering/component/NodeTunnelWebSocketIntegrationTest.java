package com.example.promptengineering.component;

import com.example.promptengineering.BaseIntegrationTest;
import com.example.promptengineering.entity.HostedNode;
import com.example.promptengineering.entity.User;
import com.example.promptengineering.model.AppRole;
import com.example.promptengineering.repository.HostedNodeRepository;
import com.example.promptengineering.service.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class NodeTunnelWebSocketIntegrationTest extends BaseIntegrationTest {

    @Autowired
    private NodeTunnelWebSocketHandler handler;

    @Autowired
    private HostedNodeRepository nodeRepo;

    @Autowired
    private UserService userService;

    @Autowired
    private ObjectMapper objectMapper;

    private UUID nodeId;
    private String authToken;
    private WebSocketSession session;
    private Map<String, Object> attributes;

    @BeforeEach
    void setUp(){
        User owner = userService.createUser("owner-" + UUID.randomUUID() + "@test.com",
                "test123", List.of(AppRole.USER));

        HostedNode node = new HostedNode();
        node.setOwner(owner);
        node.setNodeName("test-node");
        node.setModelName("llama-3");
        authToken = UUID.randomUUID().toString().replace("-", "");
        node.setAuthToken(authToken);
        node.setStatus(HostedNode.Status.OFFLINE);

        node = nodeRepo.save(node);
        nodeId = node.getId();

        session = mock(WebSocketSession.class);
        attributes = new HashMap<>();

        when(session.getId()).thenReturn("mock-session-id");
        when(session.getUri()).thenReturn(URI.create("ws://localhost/tunnel/" + nodeId));
        when(session.getAttributes()).thenReturn(attributes);
    }

    @Test
    void shouldConnectAuthenticateAndChangeStatusToOnline() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer " + authToken);
        when(session.getHandshakeHeaders()).thenReturn(headers);
        when(session.isOpen()).thenReturn(true);

        handler.afterConnectionEstablished(session);

        verify(nodeTunnelRegistry).register(eq(nodeId), eq(session));

        HostedNode updatedNode = nodeRepo.findById(nodeId).orElseThrow();
        assertThat(updatedNode.getStatus()).isEqualTo(HostedNode.Status.ONLINE);
        assertThat(updatedNode.getLastHeartbeat()).isNotNull();
        assertThat(attributes.get("nodeId")).isEqualTo(nodeId);
    }

    @Test
    void shouldRejectConnectionWithInvalidToken() throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.add("Authorization", "Bearer WRONG_TOKEN");
        when(session.getHandshakeHeaders()).thenReturn(headers);

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.NOT_ACCEPTABLE);
        verify(nodeTunnelRegistry, never()).register(any(), any());

        HostedNode node = nodeRepo.findById(nodeId).orElseThrow();
        assertThat(node.getStatus()).isEqualTo(HostedNode.Status.OFFLINE);
    }

    @Test
    void shouldHandleTextMessageAndCallRegistry(){
        String payload = "{\"correlationId\":\"123-abc\",\"result\":\"some result\"}";
        TextMessage message = new TextMessage(payload);

        handler.handleTextMessage(session, message);

        verify(nodeTunnelRegistry).handleResponse("123-abc", "some result");
    }

    @Test
    void shouldChangeStatusToOfflineOnDisconnect() {
        attributes.put("nodeId", nodeId);

        HostedNode node = nodeRepo.findById(nodeId).orElseThrow();
        node.setStatus(HostedNode.Status.ONLINE);
        nodeRepo.save(node);

        when(nodeTunnelRegistry.unregister(nodeId, session)).thenReturn(true);

        handler.afterConnectionClosed(session, CloseStatus.NORMAL);

        HostedNode updatedNode = nodeRepo.findById(nodeId).orElseThrow();
        assertThat(updatedNode.getStatus()).isEqualTo(HostedNode.Status.OFFLINE);
    }
}