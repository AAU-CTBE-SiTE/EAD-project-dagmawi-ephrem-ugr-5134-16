package com.jambridge.identity.service;

import com.jambridge.identity.dto.ProfileResponse;
import com.jambridge.identity.dto.UpsertProfileRequest;
import com.jambridge.identity.entity.MusicianProfile;
import com.jambridge.identity.entity.User;
import com.jambridge.identity.exception.ProfileAlreadyExistsException;
import com.jambridge.identity.exception.ProfileNotFoundException;
import com.jambridge.identity.repository.MusicianProfileRepository;
import com.jambridge.identity.repository.UserRepository;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProfileService {

    private final MusicianProfileRepository profileRepository;
    private final UserRepository userRepository;

    public ProfileService(MusicianProfileRepository profileRepository, UserRepository userRepository) {
        this.profileRepository = profileRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ProfileResponse createMyProfile(UUID userId, UpsertProfileRequest request) {
        if (profileRepository.existsByUserId(userId)) {
            throw new ProfileAlreadyExistsException();
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ProfileNotFoundException("User account not found"));

        MusicianProfile profile = new MusicianProfile(
                user,
                request.displayName().trim(),
                request.experienceLevel(),
                request.collaborationMode()
        );
        applyMutableFields(profile, request);
        MusicianProfile saved = profileRepository.save(profile);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ProfileResponse getMyProfile(UUID userId) {
        MusicianProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("You have not created a musician profile yet"));
        return toResponse(profile);
    }

    @Transactional
    public ProfileResponse updateMyProfile(UUID userId, UpsertProfileRequest request) {
        MusicianProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("You have not created a musician profile yet"));
        profile.setDisplayName(request.displayName().trim());
        profile.setExperienceLevel(request.experienceLevel());
        profile.setCollaborationMode(request.collaborationMode());
        applyMutableFields(profile, request);
        return toResponse(profile);
    }

    @Transactional
    public ProfileResponse updateDiscoverability(UUID userId, boolean discoverable) {
        MusicianProfile profile = profileRepository.findByUserId(userId)
                .orElseThrow(() -> new ProfileNotFoundException("You have not created a musician profile yet"));
        profile.setDiscoverable(discoverable);
        return toResponse(profile);
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfileByUserId(UUID targetUserId, UUID requesterUserId) {
        MusicianProfile profile = profileRepository.findByUserId(targetUserId)
                .orElseThrow(() -> new ProfileNotFoundException("Musician profile not found"));

        boolean isOwner = targetUserId.equals(requesterUserId);
        if (!isOwner && !profile.isDiscoverable()) {
            // Return 404 (not 403) so callers cannot probe whether a hidden profile exists.
            throw new ProfileNotFoundException("Musician profile not found");
        }
        return toResponse(profile);
    }

    private void applyMutableFields(MusicianProfile profile, UpsertProfileRequest request) {
        profile.setBio(blankToNull(request.bio()));
        profile.setCity(blankToNull(request.city()));
        profile.setCountry(blankToNull(request.country()));
        if (request.discoverable() != null) {
            profile.setDiscoverable(request.discoverable());
        }

        // Mutate existing managed sets in place so Hibernate tracks changes cleanly.
        replaceAll(profile.getMusicalRoles(), normalizeUpper(request.musicalRoles()));
        replaceAll(profile.getGenres(), normalizePreserveCase(request.genres()));
        replaceAll(profile.getSkills(), normalizePreserveCase(request.skills()));
    }

    private static void replaceAll(Set<String> target, Set<String> values) {
        target.clear();
        target.addAll(values);
    }

    private static Set<String> normalizeUpper(Collection<String> raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        for (String item : raw) {
            if (item != null && !item.isBlank()) {
                result.add(item.trim().toUpperCase(Locale.ROOT));
            }
        }
        return result;
    }

    private static Set<String> normalizePreserveCase(Collection<String> raw) {
        Set<String> result = new LinkedHashSet<>();
        if (raw == null) {
            return result;
        }
        for (String item : raw) {
            if (item != null && !item.isBlank()) {
                result.add(item.trim());
            }
        }
        return result;
    }

    private static String blankToNull(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static ProfileResponse toResponse(MusicianProfile profile) {
        List<String> roles = profile.getMusicalRoles().stream().sorted().toList();
        List<String> genres = profile.getGenres().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        List<String> skills = profile.getSkills().stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        return new ProfileResponse(
                profile.getId(),
                profile.getUser().getId(),
                profile.getDisplayName(),
                profile.getBio(),
                profile.getExperienceLevel(),
                profile.getCollaborationMode(),
                profile.getCity(),
                profile.getCountry(),
                profile.isDiscoverable(),
                roles,
                genres,
                skills,
                profile.getCreatedAt(),
                profile.getUpdatedAt()
        );
    }
}
