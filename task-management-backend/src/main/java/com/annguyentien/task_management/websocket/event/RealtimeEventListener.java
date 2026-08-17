package com.annguyentien.task_management.websocket.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.annguyentien.task_management.websocket.service.RealtimeEventBroadcaster;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class RealtimeEventListener {

	private static final Logger LOGGER = LoggerFactory.getLogger(RealtimeEventListener.class);

	private final RealtimeEventBroadcaster realtimeEventBroadcaster;

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void broadcast(RealtimeEvent event) {
		try {
			realtimeEventBroadcaster.broadcast(event);
		}
		catch (RuntimeException exception) {
			LOGGER.error("Realtime event {} could not be distributed after commit.", event.eventId(), exception);
		}
	}
}
