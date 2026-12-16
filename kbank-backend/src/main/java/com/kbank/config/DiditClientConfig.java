package com.kbank.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

@Configuration
public class DiditClientConfig {

    @Bean
    public RestTemplate diditRestTemplate() {
        return new RestTemplate();
    }
}
