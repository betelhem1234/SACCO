package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.ApprovalLimit;
import com.example.ngrxcrud.api.model.ApprovalTransactionType;
import com.example.ngrxcrud.api.model.Role;
import com.example.ngrxcrud.api.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApprovalLimitRepository extends JpaRepository<ApprovalLimit, UUID> {

    Optional<ApprovalLimit> findByUserAndTransactionType(User user, ApprovalTransactionType transactionType);

    Optional<ApprovalLimit> findByRoleAndTransactionType(Role role, ApprovalTransactionType transactionType);

    List<ApprovalLimit> findByUserId(UUID userId);

    List<ApprovalLimit> findByRoleId(UUID roleId);

    void deleteByUserId(UUID userId);

    void deleteByRoleId(UUID roleId);
}
