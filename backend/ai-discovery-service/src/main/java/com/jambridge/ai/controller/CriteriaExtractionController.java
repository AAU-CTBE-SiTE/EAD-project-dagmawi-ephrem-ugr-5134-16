package com.jambridge.ai.controller;

import com.jambridge.ai.dto.CriteriaExtractionResponse;
import com.jambridge.ai.dto.ExtractCriteriaRequest;
import com.jambridge.ai.service.CriteriaExtractionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes structured search criteria extraction from natural-language discovery queries.
 * This endpoint is strictly read-only and never mutates backend records.
 */
@RestController
@RequestMapping("/api/v1/ai/criteria")
public class CriteriaExtractionController {

    private final CriteriaExtractionService extractionService;

    public CriteriaExtractionController(CriteriaExtractionService extractionService) {
        this.extractionService = extractionService;
    }

    @PostMapping("/extract")
    public CriteriaExtractionResponse extract(@Valid @RequestBody ExtractCriteriaRequest request) {
        return extractionService.extractCriteria(request.query());
    }
}
