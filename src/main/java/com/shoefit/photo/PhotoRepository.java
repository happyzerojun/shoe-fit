package com.shoefit.photo;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PhotoRepository extends JpaRepository<Photo, Long> {
    Optional<Photo> findByStorageKeyAndMemberId(String storageKey, Long memberId);

    List<Photo> findByExpiresAtBefore(LocalDateTime now, Pageable pageable);

    /** 지운 행 수를 돌려준다. 같은 사진으로 동시에 두 번 측정하면 늦은 쪽은 0 을 받아 롤백한다(사진 1회용). */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Photo p where p.id in :ids")
    int deleteByIdIn(List<Long> ids);
}
