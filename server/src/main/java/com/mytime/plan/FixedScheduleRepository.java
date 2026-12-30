package com.mytime.plan;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface FixedScheduleRepository extends JpaRepository<FixedSchedule, Long> {

    List<FixedSchedule> findByMemberIdOrderByStartMinuteAscIdAsc(Long memberId);

    List<FixedSchedule> findByMemberIdAndIdIn(Long memberId, Collection<Long> ids);

    Optional<FixedSchedule> findByMemberIdAndExternalEventId(Long memberId, String externalEventId);
}
