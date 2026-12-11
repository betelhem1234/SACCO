package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.MemberExitRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
import java.util.List;

public interface MemberExitRequestRepository extends JpaRepository<MemberExitRequest, UUID> {
    List<MemberExitRequest> findByMemberId(UUID memberId);
    List<MemberExitRequest> findByStatus(String status);
}
