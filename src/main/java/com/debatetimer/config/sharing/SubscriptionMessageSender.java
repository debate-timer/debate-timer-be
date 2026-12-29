package com.debatetimer.config.sharing;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.converter.MessageConverter;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.stereotype.Component;

/**
 * 채널의 모든 구독자가 아닌, 특정 세션의 한 구독에만 메시지를 보낸다.
 * simple broker가 구독자에게 메시지를 보낼 때와 같은 헤더(세션·구독 식별자, 목적지)를 채워 클라이언트 출력 채널로 직접 보낸다.
 */
@Component
public class SubscriptionMessageSender {

    private final MessageChannel clientOutboundChannel;
    private final MessageConverter messageConverter;

    public SubscriptionMessageSender(
            @Lazy @Qualifier("clientOutboundChannel") MessageChannel clientOutboundChannel,
            @Lazy @Qualifier("brokerMessageConverter") MessageConverter messageConverter
    ) {
        this.clientOutboundChannel = clientOutboundChannel;
        this.messageConverter = messageConverter;
    }

    public void send(String sessionId, String subscriptionId, String destination, Object payload) {
        SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        accessor.setSessionId(sessionId);
        accessor.setSubscriptionId(subscriptionId);
        accessor.setDestination(destination);
        accessor.setLeaveMutable(true);
        Message<?> message = messageConverter.toMessage(payload, accessor.getMessageHeaders());
        if (message == null) {
            throw new IllegalStateException("구독 메시지로 변환할 수 없습니다: " + payload.getClass().getName());
        }
        clientOutboundChannel.send(message);
    }
}
