package com.utm.campushub.notification.config;

import com.utm.campushub.identity.security.JwtService;
import com.utm.campushub.identity.security.UserPrincipal;
import com.utm.campushub.identity.user.UserRepository;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.security.Principal;
import java.util.Arrays;

@Slf4j
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final StringRedisTemplate redisTemplate;

    @Value("${campushub.websocket.allowed-origins:http://localhost:5173,http://localhost:3000}")
    private String allowedOrigins;

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/queue", "/topic");
        config.setApplicationDestinationPrefixes("/app");
        config.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        String[] origins = Arrays.stream(allowedOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toArray(String[]::new);
        registry.addEndpoint("/ws")
                .setAllowedOrigins(origins)
                .withSockJS();
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }

                if (StompCommand.CONNECT.equals(accessor.getCommand())) {
                    String authHeader = accessor.getFirstNativeHeader("Authorization");
                    if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                        throw new AccessDeniedException("Missing Bearer token for WebSocket CONNECT");
                    }
                    String token = authHeader.substring(7);
                    Claims claims = jwtService.parseClaims(token);
                    String tokenType = claims.get("type", String.class);
                    String jti = claims.getId();
                    if (!"ACCESS".equals(tokenType)
                            || Boolean.TRUE.equals(redisTemplate.hasKey("campushub:jwt:blacklist:" + jti))) {
                        throw new AccessDeniedException("Invalid or revoked token for WebSocket CONNECT");
                    }
                    String matricNo = claims.getSubject();
                    var user = userRepository.findByMatricNo(matricNo)
                            .filter(u -> "ACTIVE".equalsIgnoreCase(u.getStatus()))
                            .orElseThrow(() -> new AccessDeniedException("User not active"));

                    UserPrincipal principal = new UserPrincipal(user);
                    // Use user ID as Principal name so convertAndSendToUser(userId, ...) routes properly
                    Principal wsUser = new UsernamePasswordAuthenticationToken(
                            principal, null, principal.getAuthorities()) {
                        @Override
                        public String getName() {
                            return String.valueOf(principal.getId());
                        }
                    };
                    accessor.setUser(wsUser);
                } else if (StompCommand.SUBSCRIBE.equals(accessor.getCommand())) {
                    String destination = accessor.getDestination();
                    if (destination != null && destination.startsWith("/topic/notifications/")) {
                        throw new AccessDeniedException("Direct subscription to notification topics is forbidden");
                    }
                    if (destination != null && destination.startsWith("/user/") && accessor.getUser() == null) {
                        throw new AccessDeniedException("Authentication required to subscribe to user queues");
                    }
                }
                return message;
            }
        });
    }
}
