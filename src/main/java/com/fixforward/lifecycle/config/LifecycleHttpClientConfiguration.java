package com.fixforward.lifecycle.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class LifecycleHttpClientConfiguration {

    @Bean
    RestClient.Builder lifecycleRestClientBuilder() {
        return RestClient.builder();
    }
}
