package com.mytime.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface PlanBlockRepository extends JpaRepository<PlanBlock, Long> {

    Optional<PlanBlock> findByIdAndMemberId(Long id, Long memberId);

    List<PlanBlock> findByMemberIdAndPlannerDateBetweenOrderByPlannerDateAscStartMinuteAsc(
            Long memberId, LocalDate first, LocalDate last);

    List<PlanBlock> findByMemberIdAndPlannerDateGreaterThanEqual(Long memberId, LocalDate from);

    List<PlanBlock> findByMemberIdAndTodoIdIn(Long memberId, List<Long> todoIds);
}
