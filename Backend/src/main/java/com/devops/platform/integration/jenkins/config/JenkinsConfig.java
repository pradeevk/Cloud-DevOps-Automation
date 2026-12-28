
package com.devops.platform.integration.jenkins.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestClient;

@Configuration
public class JenkinsConfig {

    @Bean
    public RestClient jenkinsRestClient(
            @Value("${app.jenkins.base-url}") String baseUrl,
            @Value("${app.jenkins.username}") String username,
            @Value("${app.jenkins.api-token}") String apiToken
    ) {
        return RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeaders(headers ->
                        headers.setBasicAuth(username, apiToken)
                )
                .defaultHeader(HttpHeaders.ACCEPT, "application/json")
                .build();
    }
}
