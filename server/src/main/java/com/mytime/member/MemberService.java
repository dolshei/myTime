package com.mytime.member;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    public record MemberView(Long id, String name, String email, List<Provider> providers,
            int sleepStartMinute, int sleepEndMinute, int weekStartDay, boolean onboarded) {
    }

    /** 한 주의 시작 요일이 바뀌어 이번 주의 시작 날짜가 옮겨졌다. */
    public record WeekStartChanged(Long memberId, LocalDate oldWeek, LocalDate newWeek) {
    }

    private final MemberRepository members;
    private final LoginIdentityRepository identities;
    private final CategoryRepository categories;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    MemberService(MemberRepository members, LoginIdentityRepository identities, CategoryRepository categories,
            ApplicationEventPublisher events, Clock clock) {
        this.members = members;
        this.identities = identities;
        this.categories = categories;
        this.events = events;
        this.clock = clock;
    }

    /** 회원과 기본 영역을 만든다. 기본 영역은 앱의 theme.ts와 같아야 한다. */
    @Transactional
    public Member join(String email, String name, Instant now) {
        Member member = members.save(new Member(email, name, now));
        categories.saveAll(List.of(
                new Category(member.getId(), "체력", "#A6E3D8", 0),
                new Category(member.getId(), "배움", "#BBD6FF", 1),
                new Category(member.getId(), "돈", "#DACDFF", 2)));
        return member;
    }

    @Transactional(readOnly = true)
    public MemberView view(Long memberId) {
        Member member = members.findById(memberId).orElseThrow();
        return new MemberView(member.getId(), member.getName(), member.getEmail(), providers(memberId),
                member.getSleepStartMinute(), member.getSleepEndMinute(), member.getWeekStartDay(), member.isOnboarded());
    }

    @Transactional(readOnly = true)
    public List<Provider> providers(Long memberId) {
        return identities.findByMemberIdOrderById(memberId).stream().map(LoginIdentity::getProvider).toList();
    }

    @Transactional
    public MemberView changeSettings(Long memberId, int sleepStart, int sleepEnd, int weekStartDay) {
        Member member = members.findForUpdate(memberId).orElseThrow();
        Instant now = clock.instant();
        LocalDate today = member.today(now);
        LocalDate oldWeek = member.weekStart(today);
        member.changeSettings(sleepStart, sleepEnd, weekStartDay, now);
        LocalDate newWeek = member.weekStart(today);
        if (!oldWeek.equals(newWeek)) {
            events.publishEvent(new WeekStartChanged(memberId, oldWeek, newWeek));
        }
        return view(memberId);
    }

    /** 회원의 모든 데이터는 외래 키의 ON DELETE CASCADE로 함께 지워진다. */
    @Transactional
    public void withdraw(Long memberId) {
        members.deleteById(memberId);
    }
}
