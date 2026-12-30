package com.mytime.member;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberService {

    public record MemberView(Long id, String name, String email, List<Provider> providers) {
    }

    private final MemberRepository members;
    private final LoginIdentityRepository identities;
    private final CategoryRepository categories;

    MemberService(MemberRepository members, LoginIdentityRepository identities, CategoryRepository categories) {
        this.members = members;
        this.identities = identities;
        this.categories = categories;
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
        return new MemberView(member.getId(), member.getName(), member.getEmail(), providers(memberId));
    }

    @Transactional(readOnly = true)
    public List<Provider> providers(Long memberId) {
        return identities.findByMemberIdOrderById(memberId).stream().map(LoginIdentity::getProvider).toList();
    }

    /** 회원의 모든 데이터는 외래 키의 ON DELETE CASCADE로 함께 지워진다. */
    @Transactional
    public void withdraw(Long memberId) {
        members.deleteById(memberId);
    }
}
