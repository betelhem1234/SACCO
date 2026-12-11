package com.example.ngrxcrud.api.config;

import com.example.ngrxcrud.api.security.JwtUtil;
import com.example.ngrxcrud.api.security.UserDetailsServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * Authenticates STOMP CONNECT frames with the JWT sent in the Authorization
 * native header (browsers cannot set headers on the WebSocket handshake, so the
 * token travels in the first STOMP frame instead). The principal is cached in
 * the session attributes so later SUBSCRIBE/UNSUBSCRIBE/... frames from the
 * same session resolve {@code /user/...} destinations correctly.
 */
@Component
public class WebSocketAuthInterceptor implements ChannelInterceptor {

    /** Session-attribute key holding the authenticated principal from CONNECT. */
    public static final String SESSION_PRINCIPAL = "principal";

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private UserDetailsServiceImpl userDetailsService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }

        if (StompCommand.CONNECT.equals(accessor.getCommand())) {
            String auth = accessor.getFirstNativeHeader("Authorization");
            if (auth != null && auth.startsWith("Bearer ")) {
                String token = auth.substring(7);
                if (jwtUtil.validateJwtToken(token)) {
                    String email = jwtUtil.getUserNameFromJwtToken(token);
                    UserDetails userDetails = userDetailsService.loadUserByUsername(email);
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    accessor.setUser(authentication);
                    if (accessor.getSessionAttributes() != null) {
                        accessor.getSessionAttributes().put(SESSION_PRINCIPAL, authentication);
                    }
                } else {

                }
            } else {

            }
        } else if (accessor.getUser() == null
                && accessor.getSessionAttributes() != null
                && accessor.getSessionAttributes().get(SESSION_PRINCIPAL) instanceof Principal principal) {
            accessor.setUser(principal);
        } else {

        }
        return message;
    }
}