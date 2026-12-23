package com.mediaportal.cms.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI mediaPortalOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Media Portal CMS API")
                        .version("1.0.0")
                        .description("REST API for managing articles, videos, podcasts with episodes, "
                                + "and Redis-powered popularity ranking and caching."));
    }
}
