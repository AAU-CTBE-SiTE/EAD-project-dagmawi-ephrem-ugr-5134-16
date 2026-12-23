package com.jambridge.identity.repository;

import com.jambridge.identity.entity.MusicianProfile;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface MusicianProfileRepository extends JpaRepository<MusicianProfile, UUID>,
        JpaSpecificationExecutor<MusicianProfile> {

    Optional<MusicianProfile> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    List<MusicianProfile> findByUserIdIn(Collection<UUID> userIds);
}
