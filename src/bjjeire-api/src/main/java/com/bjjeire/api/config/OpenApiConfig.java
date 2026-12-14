package com.bjjeire.api.config;

import com.bjjeire.api.common.AiTool;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import java.util.Map;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.method.HandlerMethod;

@Configuration
public class OpenApiConfig {
    private static final String BEARER_AUTH = "BearerAuth";

    @Bean
    OpenAPI bjjEireOpenApi() {
        return new OpenAPI()
                .info(new Info().title("BjjEire API").version("v1").description("API for BjjEire services."))
                .components(new Components()
                        .addSecuritySchemes(
                                BEARER_AUTH,
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("JWT")));
    }

    @Bean
    OperationCustomizer bearerAuthOperationCustomizer() {
        return (operation, handlerMethod) -> {
            if (operation.getSecurity() == null && requiresBearerAuth(handlerMethod)) {
                operation.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
            }
            AiTool tool = handlerMethod.getMethodAnnotation(AiTool.class);
            if (tool != null) {
                operation.addExtension(
                        "x-ai-tool",
                        Map.of(
                                "kind", tool.kind(),
                                "confirm", Boolean.toString(tool.confirm()),
                                "summary", tool.summary()));
            }

            return operation;
        };
    }

    private static boolean requiresBearerAuth(HandlerMethod handlerMethod) {
        return handlerMethod.hasMethodAnnotation(PostMapping.class)
                || handlerMethod.hasMethodAnnotation(PutMapping.class)
                || handlerMethod.hasMethodAnnotation(DeleteMapping.class);
    }
}
