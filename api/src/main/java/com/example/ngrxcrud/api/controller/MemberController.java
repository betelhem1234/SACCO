package com.example.ngrxcrud.api.controller;

import com.example.ngrxcrud.api.model.Member;
import com.example.ngrxcrud.api.service.MemberService;
import com.example.ngrxcrud.api.util.SecurityUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/members")
@CrossOrigin(origins = "*")
public class MemberController {

    @Autowired
    private MemberService memberService;
    
    @Autowired
    private com.example.ngrxcrud.api.service.MemberStatementService memberStatementService;

    @GetMapping("/{id}/statement")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public com.example.ngrxcrud.api.dto.MemberStatementDto getMemberStatement(
            @PathVariable UUID id,
            @RequestParam(required = false) Long startDate,
            @RequestParam(required = false) Long endDate) {
        return memberStatementService.getMemberStatement(id, startDate, endDate);
    }

    @GetMapping
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public List<Member> getAllMembers() {
        return memberService.getAllMembers();
    }

    @GetMapping("/paged")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public Page<Member> getMembersPaged(
            @PageableDefault(size = 20, sort = "registrationDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return memberService.getMembersPage(pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('MEMBER_READ')")
    public Member getMember(@PathVariable UUID id) {
        return memberService.getMemberById(id);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('MEMBER_CREATE')")
    public Member addMember(@RequestBody Member member) {
        return memberService.createMember(member, SecurityUtil.currentUserId());
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('MEMBER_UPDATE')")
    public Member updateMember(@PathVariable UUID id, @RequestBody Member member) {
        return memberService.updateMember(id, member, SecurityUtil.currentUserId());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('MEMBER_DELETE')")
    public void deleteMember(@PathVariable UUID id) {
        memberService.deleteMember(id, SecurityUtil.currentUserId());
    }
}
