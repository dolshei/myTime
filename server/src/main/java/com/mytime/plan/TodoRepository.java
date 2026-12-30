package com.mytime.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TodoRepository extends JpaRepository<Todo, Long> {

    Optional<Todo> findByIdAndMemberId(Long id, Long memberId);

    List<Todo> findByMemberIdAndWeekStartDateBetweenOrderById(Long memberId, LocalDate first, LocalDate last);

    List<Todo> findByMemberIdAndWeekStartDateGreaterThanEqual(Long memberId, LocalDate from);
}
