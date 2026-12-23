package com.jambridge.identity.controller;

import com.jambridge.identity.dto.MusicianSearchCriteria;
import com.jambridge.identity.dto.PagedResponse;
import com.jambridge.identity.dto.ProfileResponse;
import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import com.jambridge.identity.service.ProfileService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/musicians")
public class MusicianDiscoveryController {

    private final ProfileService profileService;

    public MusicianDiscoveryController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ProfileResponse>> searchMusicians(
            @RequestParam(required = false) String q,
            @RequestParam(name = "role", required = false) List<String> roles,
            @RequestParam(name = "genre", required = false) List<String> genres,
            @RequestParam(name = "skill", required = false) List<String> skills,
            @RequestParam(required = false) ExperienceLevel experienceLevel,
            @RequestParam(required = false) CollaborationMode collaborationMode,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String country,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "newest") String sortBy
    ) {
        MusicianSearchCriteria criteria = new MusicianSearchCriteria(
                q,
                roles,
                genres,
                skills,
                experienceLevel,
                collaborationMode,
                city,
                country
        );
        return ResponseEntity.ok(profileService.searchMusicians(criteria, page, size, sortBy));
    }
}
