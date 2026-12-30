package com.mytime.plan;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

interface FixedScheduleRepository extends JpaRepository<FixedSchedule, Long> {

    List<FixedSchedule> findByMemberIdOrderByStartMinuteAscIdAsc(Long memberId);

    List<FixedSchedule> findByMemberIdAndIdIn(Long memberId, Collection<Long> ids);
}
