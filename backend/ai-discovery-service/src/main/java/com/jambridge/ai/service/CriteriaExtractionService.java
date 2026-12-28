package com.jambridge.ai.service;

import com.jambridge.ai.dto.CriteriaExtractionResponse;
import com.jambridge.ai.dto.RawExtractedCriteria;
import com.jambridge.ai.exception.AiProviderUnavailableException;
import com.jambridge.ai.exception.InvalidExtractionOutputException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

/**
 * Converts a natural-language JamBridge discovery query into validated, typed search criteria.
 * <p>
 * Pipeline: prompt templates → {@link BeanOutputConverter} JSON schema instructions →
 * Ollama {@link SpringAiPromptExecutor} → markdown-fence cleanup → JSON parse →
 * {@link CriteriaNormalizer} validation &amp; normalization.
 */
@Service
public class CriteriaExtractionService {

    private static final Logger log = LoggerFactory.getLogger(CriteriaExtractionService.class);
    private static final Pattern CODE_FENCE_PATTERN = Pattern.compile(
            "^\\s*```(?:json)?\\s*(.*?)\\s*```\\s*$",
            Pattern.DOTALL | Pattern.CASE_INSENSITIVE
    );

    private final SpringAiPromptExecutor promptExecutor;
    private final CriteriaNormalizer normalizer;
    private final Resource systemPromptResource;
    private final Resource userPromptResource;
    private final String configuredModel;
    private final BeanOutputConverter<RawExtractedCriteria> outputConverter;

    public CriteriaExtractionService(
            SpringAiPromptExecutor promptExecutor,
            CriteriaNormalizer normalizer,
            @Value("classpath:prompts/criteria-extraction-system.st") Resource systemPromptResource,
            @Value("classpath:prompts/criteria-extraction-user.st") Resource userPromptResource,
            @Value("${spring.ai.ollama.chat.options.model:qwen2.5:3b}") String configuredModel
    ) {
        this.promptExecutor = promptExecutor;
        this.normalizer = normalizer;
        this.systemPromptResource = systemPromptResource;
        this.userPromptResource = userPromptResource;
        this.configuredModel = configuredModel;
        this.outputConverter = new BeanOutputConverter<>(RawExtractedCriteria.class);
    }

    public CriteriaExtractionResponse extractCriteria(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim();
        String systemPrompt = new PromptTemplate(systemPromptResource)
                .render(Map.of("format", outputConverter.getFormat()));
        String userPrompt = new PromptTemplate(userPromptResource)
                .render(Map.of("query", query));

        String rawModelOutput = invokeModel(systemPrompt, userPrompt);
        RawExtractedCriteria parsed = parseModelOutput(rawModelOutput);
        CriteriaNormalizer.NormalizationResult normalized = normalizer.normalize(parsed);

        return new CriteriaExtractionResponse(
                query,
                normalized.criteria(),
                configuredModel,
                "LLM",
                normalized.warnings()
        );
    }

    private String invokeModel(String systemPrompt, String userPrompt) {
        try {
            return promptExecutor.complete(systemPrompt, userPrompt);
        } catch (RestClientException ex) {
            log.warn("Ollama criteria extraction failed at transport layer: {}", ex.getMessage());
            throw new AiProviderUnavailableException("AI extraction service is currently unavailable", ex);
        } catch (RuntimeException ex) {
            // Spring AI may wrap RestClientException or socket timeouts inside runtime exceptions.
            if (isTransportFailure(ex)) {
                log.warn("Ollama criteria extraction failed (wrapped transport error): {}", ex.getMessage());
                throw new AiProviderUnavailableException("AI extraction service is currently unavailable", ex);
            }
            throw ex;
        }
    }

    private RawExtractedCriteria parseModelOutput(String rawModelOutput) {
        if (rawModelOutput == null || rawModelOutput.isBlank()) {
            throw new InvalidExtractionOutputException("LLM returned an empty response");
        }
        String cleaned = stripCodeFences(rawModelOutput);
        try {
            return outputConverter.convert(cleaned);
        } catch (RuntimeException ex) {
            log.warn("Failed to parse LLM criteria output: {}", ex.getMessage());
            throw new InvalidExtractionOutputException(
                    "LLM returned output that could not be parsed as search criteria JSON",
                    ex
            );
        }
    }

    String stripCodeFences(String text) {
        Matcher matcher = CODE_FENCE_PATTERN.matcher(text);
        if (matcher.matches()) {
            return matcher.group(1).trim();
        }
        return text.trim();
    }

    private boolean isTransportFailure(Throwable ex) {
        Throwable cursor = ex;
        while (cursor != null) {
            if (cursor instanceof RestClientException || cursor instanceof java.net.SocketTimeoutException
                    || cursor instanceof java.net.ConnectException) {
                return true;
            }
            cursor = cursor.getCause();
        }
        return false;
    }
}
