package com.mytime.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface DoRecordRepository extends JpaRepository<DoRecord, Long> {

    Optional<DoRecord> findByIdAndMemberId(Long id, Long memberId);

    List<DoRecord> findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(
            Long memberId, LocalDate first, LocalDate last);
}
