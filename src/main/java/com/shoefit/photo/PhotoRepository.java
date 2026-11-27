package com.shoefit.photo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PhotoRepository extends JpaRepository<Photo, Long> {
    Optional<Photo> findByStorageKeyAndMemberId(String storageKey, Long memberId);

    List<Photo> findByExpiresAtBefore(LocalDateTime now, Pageable pageable);
}
