package com.swain.ChargeHarbour.config;

import java.util.concurrent.Executor;

import com.swain.ChargeHarbour.realtime.ChangeSocket;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
@EnableAsync
public class WebSocketConfiguration implements WebSocketConfigurer {

    private final ChangeSocket changes;
    private final PlatformProperties properties;

    public WebSocketConfiguration(ChangeSocket changes, PlatformProperties properties) {
        this.changes = changes;
        this.properties = properties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(changes, "/ws").setAllowedOrigins(properties.allowedOrigins().toArray(String[]::new));
    }

    @Bean
    static Executor webSocketEvents() {
        var executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("socket-events-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(256);
        executor.setRejectedExecutionHandler((task, pool) ->
                LoggerFactory.getLogger(WebSocketConfiguration.class).warn("Dropped WebSocket notification"));
        return executor;
    }
}
