package com.annguyentien.task_management.websocket.config;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

/**
 * Selects the single ticket protocol that the authenticated browser requested.
 * Ticket validation and atomic consumption occur in the security filter before
 * Spring reaches this handshake handler.
 */
@Component
public class WebSocketTicketHandshakeHandler extends DefaultHandshakeHandler {

	@Override
	protected String selectProtocol(List<String> requestedProtocols, WebSocketHandler webSocketHandler) {
		return requestedProtocols.size() == 1 ? requestedProtocols.get(0) : null;
	}
}
