package com.twiggy.mcp;

import io.modelcontextprotocol.common.McpTransportContext;
import org.springframework.ai.mcp.customizer.McpServerCustomizer;
import org.springframework.ai.mcp.server.webmvc.transport.WebMvcStatelessServerTransport;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Map;

// BearerTokenFilter has already checked the token and stored the user id in the
// SecurityContext. Here we copy that id into the MCP transport context, which is
// what every tool handler receives. Tools never take a user id as an argument.
@Configuration
public class McpAuthConfig {

    static final String USER_ID = "twiggy_user_id";

    @Bean
    McpServerCustomizer<WebMvcStatelessServerTransport.Builder> userContextExtractor() {
        return builder -> builder.contextExtractor(request -> {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth == null || !(auth.getPrincipal() instanceof Long userId)) {
                return McpTransportContext.EMPTY;
            }
            return McpTransportContext.create(Map.of(USER_ID, userId));
        });
    }
}
