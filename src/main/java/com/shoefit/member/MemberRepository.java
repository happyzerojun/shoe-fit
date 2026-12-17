package com.shoefit.member;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByKakaoId(String kakaoId);

    // uk_member_kakao_id 의 접두어(LIKE 'guest-%')로 좁힌다. 게스트는 시간당 수십 명 수준이다.
    long countByKakaoIdStartingWithAndCreatedAtAfter(String kakaoIdPrefix, LocalDateTime since);

    @Query("select m.id from Member m where m.kakaoId like concat(:prefix, '%') and m.createdAt < :cutoff order by m.id")
    List<Long> findIdsByKakaoIdPrefixCreatedBefore(String prefix, LocalDateTime cutoff, Pageable pageable);
}
