package com.jambridge.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.jambridge.identity.dto.MusicianSearchCriteria;
import com.jambridge.identity.dto.PagedResponse;
import com.jambridge.identity.dto.ProfileResponse;
import com.jambridge.identity.dto.UpsertProfileRequest;
import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import com.jambridge.identity.entity.MusicianProfile;
import com.jambridge.identity.entity.User;
import com.jambridge.identity.exception.ProfileAlreadyExistsException;
import com.jambridge.identity.exception.ProfileNotFoundException;
import com.jambridge.identity.repository.MusicianProfileRepository;
import com.jambridge.identity.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {

    @Mock
    private MusicianProfileRepository profileRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ProfileService profileService;

    private static UpsertProfileRequest sampleRequest() {
        return new UpsertProfileRequest(
                "  Aria Keys  ",
                "   ",
                ExperienceLevel.ADVANCED,
                CollaborationMode.HYBRID,
                "  ",
                " Ethiopia ",
                null,
                Set.of(" pianist ", "PRODUCER"),
                Set.of(" Jazz ", "Neo-Soul"),
                Set.of("Ableton Live")
        );
    }

    @Test
    void createMyProfileRejectsDuplicateProfile() {
        UUID userId = UUID.randomUUID();
        when(profileRepository.existsByUserId(userId)).thenReturn(true);

        assertThatThrownBy(() -> profileService.createMyProfile(userId, sampleRequest()))
                .isInstanceOf(ProfileAlreadyExistsException.class);
    }

    @Test
    void createMyProfileRejectsMissingUserAccount() {
        UUID userId = UUID.randomUUID();
        when(profileRepository.existsByUserId(userId)).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.createMyProfile(userId, sampleRequest()))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void createMyProfileNormalizesFieldsAndDefaultsDiscoverableTrue() {
        UUID userId = UUID.randomUUID();
        User user = new User("aria@example.com", "hashed");
        ReflectionTestUtils.setField(user, "id", userId);

        when(profileRepository.existsByUserId(userId)).thenReturn(false);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));
        when(profileRepository.save(any(MusicianProfile.class))).thenAnswer(inv -> inv.getArgument(0));

        ProfileResponse response = profileService.createMyProfile(userId, sampleRequest());

        assertThat(response.displayName()).isEqualTo("Aria Keys");
        assertThat(response.bio()).isNull();
        assertThat(response.city()).isNull();
        assertThat(response.country()).isEqualTo("Ethiopia");
        assertThat(response.discoverable()).isTrue();
        assertThat(response.musicalRoles()).containsExactly("PIANIST", "PRODUCER");
        assertThat(response.genres()).containsExactly("Jazz", "Neo-Soul");
    }

    @Test
    void updateMyProfileAndDiscoverabilityThrowWhenMissing() {
        UUID userId = UUID.randomUUID();
        when(profileRepository.findByUserId(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> profileService.updateMyProfile(userId, sampleRequest()))
                .isInstanceOf(ProfileNotFoundException.class);
        assertThatThrownBy(() -> profileService.updateDiscoverability(userId, false))
                .isInstanceOf(ProfileNotFoundException.class);
    }

    @Test
    void searchMusiciansClampsBoundsAndFallsBackToDefaultSort() {
        when(profileRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        MusicianSearchCriteria criteria = new MusicianSearchCriteria(null, null, null, null, null, null, null, null);
        PagedResponse<ProfileResponse> response = profileService.searchMusicians(criteria, -5, 200, "DROP TABLE");

        assertThat(response.content()).isEmpty();

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(profileRepository).findAll(any(Specification.class), captor.capture());

        Pageable used = captor.getValue();
        assertThat(used.getPageNumber()).isEqualTo(0);
        assertThat(used.getPageSize()).isEqualTo(50);
        assertThat(used.getSort()).isEqualTo(Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id")));
    }

    @Test
    void batchLookupReturnsEmptyListWhenNoProfilesExist() {
        UUID requester = UUID.randomUUID();
        when(profileRepository.findByUserIdIn(any())).thenReturn(List.of());

        assertThat(profileService.batchLookupProfiles(Set.of(UUID.randomUUID()), requester)).isEmpty();
    }
}
