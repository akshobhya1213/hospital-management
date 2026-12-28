package com.medicore;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
@Configuration
class OpenApiConfig {
 @Bean OpenAPI apiDocs(){return new OpenAPI().info(new Info().title("MediCore Hospital API").version("1.0").description("Portfolio demo. Authenticate at POST /api/auth/login, then enter the returned JWT under Authorize."))
 .components(new Components().addSecuritySchemes("bearerAuth",new SecurityScheme().name("bearerAuth").type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
 .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));}
}
