package com.mytime.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface FixedCheckRepository extends JpaRepository<FixedCheck, Long> {

    Optional<FixedCheck> findByFixedScheduleIdAndPlannerDate(Long fixedScheduleId, LocalDate plannerDate);

    List<FixedCheck> findByFixedScheduleIdAndPlannerDateGreaterThanEqual(Long fixedScheduleId, LocalDate from);

    List<FixedCheck> findByMemberIdAndPlannerDateBetween(Long memberId, LocalDate first, LocalDate last);
}
