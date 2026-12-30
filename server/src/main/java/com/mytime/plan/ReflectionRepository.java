package com.mytime.plan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ReflectionRepository extends JpaRepository<Reflection, Long> {

    Optional<Reflection> findByMemberIdAndPeriodAndStartDate(Long memberId, Reflection.Period period, LocalDate startDate);

    List<Reflection> findByMemberIdAndStartDateBetween(Long memberId, LocalDate first, LocalDate last);
}
