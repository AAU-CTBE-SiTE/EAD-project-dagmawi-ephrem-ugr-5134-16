package com.jambridge.ai.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Configures Spring AI's Ollama client with explicit connect/read timeouts isolated from
 * downstream JamBridge microservice clients.
 */
@Configuration
@EnableConfigurationProperties(OllamaClientProperties.class)
public class OllamaClientConfig {

    @Bean
    public OllamaApi ollamaApi(
            OllamaClientProperties properties,
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String baseUrl
    ) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        ClientHttpRequestFactory requestFactory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        RestClient.Builder ollamaRestClientBuilder = RestClient.builder()
                .requestFactory(requestFactory);

        return OllamaApi.builder()
                .baseUrl(baseUrl)
                .restClientBuilder(ollamaRestClientBuilder)
                .build();
    }

    @Bean
    @Qualifier("ollamaHealthRestClient")
    public RestClient ollamaHealthRestClient(
            OllamaClientProperties properties,
            @Value("${spring.ai.ollama.base-url:http://localhost:11434}") String baseUrl
    ) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.healthTimeout());
        ClientHttpRequestFactory requestFactory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .build();
    }

    @Bean
    public ChatClient ollamaChatClient(ChatClient.Builder chatClientBuilder) {
        return chatClientBuilder.build();
    }
}
