package com.example.ngrxcrud.api.config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket endpoint. Client frames are relayed to a RabbitMQ
 * STOMP broker; in-app messages sent through SimpMessagingTemplate reach
 * connected users on their /user/queue/notifications destination.
 */
@Configuration
@EnableWebSocketMessageBroker
@EnableScheduling
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Value("${app.stomp.relay-host:rabbitmq}")
    private String relayHost;

    @Value("${app.stomp.relay-port:61613}")
    private int relayPort;

    @Value("${app.stomp.system-login:guest}")
    private String systemLogin;

    @Value("${app.stomp.system-passcode:guest}")
    private String systemPasscode;

    @Value("${app.stomp.client-login:guest}")
    private String clientLogin;

    @Value("${app.stomp.client-passcode:guest}")
    private String clientPasscode;

    @Autowired
    private org.springframework.messaging.support.ChannelInterceptor webSocketAuthInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableStompBrokerRelay("/topic", "/queue")
                .setRelayHost(relayHost)
                .setRelayPort(relayPort)
                .setSystemLogin(systemLogin)
                .setSystemPasscode(systemPasscode)
                .setClientLogin(clientLogin)
                .setClientPasscode(clientPasscode)
                .setVirtualHost("/");
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(webSocketAuthInterceptor);
    }
}