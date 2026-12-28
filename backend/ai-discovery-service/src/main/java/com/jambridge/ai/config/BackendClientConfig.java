package com.jambridge.ai.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.ClientHttpRequestFactorySettings;
import org.springframework.cloud.client.loadbalancer.LoadBalancerInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Builds isolated, read-only {@link RestClient} beans for {@code identity-service} and
 * {@code collaboration-service} with dedicated timeouts and optional Eureka load balancing.
 * <p>
 * Attaching {@link LoadBalancerInterceptor} selectively here (instead of globally) ensures
 * Ollama's {@link RestClient} is never routed through Eureka.
 */
@Configuration
@EnableConfigurationProperties(BackendClientProperties.class)
public class BackendClientConfig {

    @Bean
    @Qualifier("identityRestClient")
    public RestClient identityRestClient(
            BackendClientProperties properties,
            ObjectProvider<LoadBalancerInterceptor> loadBalancerInterceptorProvider
    ) {
        return buildBackendClient(
                properties.identityServiceUrl(),
                properties,
                loadBalancerInterceptorProvider
        );
    }

    @Bean
    @Qualifier("collaborationRestClient")
    public RestClient collaborationRestClient(
            BackendClientProperties properties,
            ObjectProvider<LoadBalancerInterceptor> loadBalancerInterceptorProvider
    ) {
        return buildBackendClient(
                properties.collaborationServiceUrl(),
                properties,
                loadBalancerInterceptorProvider
        );
    }

    private RestClient buildBackendClient(
            String baseUrl,
            BackendClientProperties properties,
            ObjectProvider<LoadBalancerInterceptor> loadBalancerInterceptorProvider
    ) {
        ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.defaults()
                .withConnectTimeout(properties.connectTimeout())
                .withReadTimeout(properties.readTimeout());
        ClientHttpRequestFactory requestFactory = ClientHttpRequestFactoryBuilder.detect().build(settings);

        RestClient.Builder builder = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory);

        if (properties.useLoadBalancer()) {
            LoadBalancerInterceptor interceptor = loadBalancerInterceptorProvider.getIfAvailable();
            if (interceptor != null) {
                builder.requestInterceptor(interceptor);
            }
        }
        return builder.build();
    }
}
