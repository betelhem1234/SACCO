package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.model.Member;
import com.example.ngrxcrud.api.repository.MemberRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class MemberService {

    @Autowired
    private MemberRepository memberRepository;

    @Autowired(required = false)
    private AuditService auditService;

    @Transactional(readOnly = true)
    public List<Member> getAllMembers() {
        return memberRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Page<Member> getMembersPage(Pageable pageable) {
        return memberRepository.findAll(pageable);
    }

    @Transactional(readOnly = true)
    public Member getMemberById(UUID id) {
        return memberRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Member not found with ID: " + id));
    }

    public Member createMember(Member member, UUID currentUserId) {
        validateMemberData(member);

        if (member.getRegistrationDate() == null || member.getRegistrationDate() == 0) {
            member.setRegistrationDate(System.currentTimeMillis());
        }
        if (member.getReg_date() == null || member.getReg_date() == 0) {
            member.setReg_date(member.getRegistrationDate());
        }
        if (member.getStatus() == null) {
            member.setStatus(1); // Active by default
        }

        linkRelations(member);
        Member saved = memberRepository.save(member);
        if (auditService != null) {
            auditService.log("ADD", "MEMBER", "Member", saved.getId().toString(),
                    "Created member: " + saved.getFullName(), null, saved);
        }
        return saved;
    }

    public Member updateMember(UUID id, Member incoming, UUID currentUserId) {
        Member existing = getMemberById(id);
        validateMemberData(incoming);

        incoming.setId(id);
        if (incoming.getRegistrationDate() == null) {
            incoming.setRegistrationDate(existing.getRegistrationDate());
        }

        linkRelations(incoming);
        Member updated = memberRepository.save(incoming);
        if (auditService != null) {
            auditService.log("EDIT", "MEMBER", "Member", id.toString(),
                    "Updated member: " + updated.getFullName(), existing, updated);
        }
        return updated;
    }

    public void deleteMember(UUID id, UUID currentUserId) {
        Member member = getMemberById(id);
        memberRepository.delete(member);
        if (auditService != null) {
            auditService.log("DELETE", "MEMBER", "Member", id.toString(),
                    "Deleted member: " + member.getFullName(), member, null);
        }
    }

    private void validateMemberData(Member member) {
        if (member.getFullName() == null || member.getFullName().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Member full name is required");
        }
    }

    private void linkRelations(Member member) {
        if (member.getBeneficiaries() != null) {
            member.getBeneficiaries().forEach(b -> b.setMember(member));
        }
        if (member.getReferrals() != null) {
            member.getReferrals().forEach(r -> r.setMember(member));
        }
    }
}
