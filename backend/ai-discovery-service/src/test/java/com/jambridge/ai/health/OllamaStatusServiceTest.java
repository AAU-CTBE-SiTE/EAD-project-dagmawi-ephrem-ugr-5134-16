package com.jambridge.ai.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.jambridge.ai.config.OllamaClientProperties;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class OllamaStatusServiceTest {

    private static final String BASE_URL = "http://localhost:11434";

    private OllamaStatusService buildService(
            String model,
            boolean healthCheckEnabled,
            MockRestServiceServer[] serverOut
    ) {
        RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
        serverOut[0] = MockRestServiceServer.bindTo(builder).build();
        OllamaClientProperties props = new OllamaClientProperties(
                Duration.ofSeconds(2),
                Duration.ofSeconds(10),
                Duration.ofSeconds(2),
                healthCheckEnabled
        );
        return new OllamaStatusService(builder.build(), props, BASE_URL, model);
    }

    @Test
    void returnsAiModeWhenReachableAndConfiguredModelIsPresent() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("qwen2.5:3b", true, holder);

        holder[0].expect(requestTo(BASE_URL + "/api/tags"))
                .andRespond(withSuccess(
                        """
                        {"models":[{"name":"qwen2.5:3b"},{"name":"llama3.2:latest"}]}
                        """,
                        MediaType.APPLICATION_JSON
                ));

        OllamaStatus status = service.checkStatus();

        assertThat(status.enabled()).isTrue();
        assertThat(status.reachable()).isTrue();
        assertThat(status.modelAvailable()).isTrue();
        assertThat(status.mode()).isEqualTo("AI");
        assertThat(status.isOperational()).isTrue();
        assertThat(status.availableModels()).containsExactly("qwen2.5:3b", "llama3.2:latest");
        holder[0].verify();
    }

    @Test
    void matchesLatestTagWhenConfiguredModelOmitsTag() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("llama3.2", true, holder);

        holder[0].expect(requestTo(BASE_URL + "/api/tags"))
                .andRespond(withSuccess(
                        """
                        {"models":[{"name":"llama3.2:latest"}]}
                        """,
                        MediaType.APPLICATION_JSON
                ));

        OllamaStatus status = service.checkStatus();

        assertThat(status.modelAvailable()).isTrue();
        assertThat(status.isOperational()).isTrue();
        holder[0].verify();
    }

    @Test
    void returnsFallbackModeWhenModelIsMissing() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("qwen2.5:3b", true, holder);

        holder[0].expect(requestTo(BASE_URL + "/api/tags"))
                .andRespond(withSuccess(
                        """
                        {"models":[{"name":"mistral:7b"}]}
                        """,
                        MediaType.APPLICATION_JSON
                ));

        OllamaStatus status = service.checkStatus();

        assertThat(status.reachable()).isTrue();
        assertThat(status.modelAvailable()).isFalse();
        assertThat(status.mode()).isEqualTo("FALLBACK");
        assertThat(status.isOperational()).isFalse();
        assertThat(status.message()).contains("qwen2.5:3b");
        holder[0].verify();
    }

    @Test
    void returnsFallbackModeWhenOllamaIsUnreachable() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("qwen2.5:3b", true, holder);

        holder[0].expect(requestTo(BASE_URL + "/api/tags"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused");
                });

        OllamaStatus status = service.checkStatus();

        assertThat(status.reachable()).isFalse();
        assertThat(status.modelAvailable()).isFalse();
        assertThat(status.mode()).isEqualTo("FALLBACK");
        assertThat(status.message()).contains("Connection refused");
        holder[0].verify();
    }

    @Test
    void returnsFallbackModeOnHttpError() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("qwen2.5:3b", true, holder);

        holder[0].expect(requestTo(BASE_URL + "/api/tags"))
                .andRespond(withResourceNotFound());

        OllamaStatus status = service.checkStatus();

        assertThat(status.reachable()).isFalse();
        assertThat(status.mode()).isEqualTo("FALLBACK");
        holder[0].verify();
    }

    @Test
    void skipsHttpCallWhenHealthCheckDisabled() {
        MockRestServiceServer[] holder = new MockRestServiceServer[1];
        OllamaStatusService service = buildService("qwen2.5:3b", false, holder);

        OllamaStatus status = service.checkStatus();

        assertThat(status.enabled()).isFalse();
        assertThat(status.reachable()).isFalse();
        assertThat(status.mode()).isEqualTo("FALLBACK");
        holder[0].verify();
    }
}
