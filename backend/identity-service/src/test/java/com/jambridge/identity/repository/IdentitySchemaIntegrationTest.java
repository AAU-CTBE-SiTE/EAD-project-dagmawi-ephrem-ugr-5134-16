package com.jambridge.identity.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jambridge.identity.entity.CollaborationMode;
import com.jambridge.identity.entity.ExperienceLevel;
import com.jambridge.identity.entity.MusicianProfile;
import com.jambridge.identity.entity.Role;
import com.jambridge.identity.entity.User;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class IdentitySchemaIntegrationTest {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private MusicianProfileRepository musicianProfileRepository;

    @Test
    void seedsDefaultAuthorizationRoles() {
        assertThat(roleRepository.findByName("ROLE_USER")).isPresent();
        assertThat(roleRepository.findByName("ROLE_ADMIN")).isPresent();
    }

    @Test
    void persistsUserWithRoleAndMusicianProfileCollections() {
        Role userRole = roleRepository.findByName("ROLE_USER").orElseThrow();

        User user = new User("  Alice@Example.COM ", "hashed-password");
        user.addRole(userRole);
        User savedUser = userRepository.saveAndFlush(user);

        assertThat(savedUser.getId()).isNotNull();
        assertThat(savedUser.getEmail()).isEqualTo("alice@example.com");
        assertThat(savedUser.getRoles()).containsExactly(userRole);
        assertThat(savedUser.getCreatedAt()).isNotNull();
        assertThat(savedUser.getUpdatedAt()).isNotNull();

        MusicianProfile profile = new MusicianProfile(
                savedUser,
                "Alice Synth",
                ExperienceLevel.ADVANCED,
                CollaborationMode.HYBRID
        );
        profile.setBio("Analog synth player and producer.");
        profile.setCity("Addis Ababa");
        profile.setCountry("Ethiopia");
        profile.setMusicalRoles(Set.of("PRODUCER", "KEYBOARDIST"));
        profile.setGenres(Set.of("Synthwave", "Jazz"));
        profile.setSkills(Set.of("Ableton Live", "Sound Design"));

        MusicianProfile savedProfile = musicianProfileRepository.saveAndFlush(profile);

        assertThat(savedProfile.getId()).isNotNull();
        assertThat(savedProfile.isDiscoverable()).isTrue();
        assertThat(musicianProfileRepository.findByUserId(savedUser.getId()))
                .isPresent()
                .get()
                .satisfies(found -> {
                    assertThat(found.getMusicalRoles()).containsExactlyInAnyOrder("PRODUCER", "KEYBOARDIST");
                    assertThat(found.getGenres()).containsExactlyInAnyOrder("Synthwave", "Jazz");
                    assertThat(found.getSkills()).containsExactlyInAnyOrder("Ableton Live", "Sound Design");
                });
    }

    @Test
    void enforcesUniqueEmailConstraint() {
        userRepository.saveAndFlush(new User("dup@example.com", "hash-1"));

        assertThatThrownBy(() -> userRepository.saveAndFlush(new User("DUP@example.com", "hash-2")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
