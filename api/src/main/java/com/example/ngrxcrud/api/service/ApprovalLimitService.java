package com.example.ngrxcrud.api.service;

import com.example.ngrxcrud.api.dto.ApprovalLimitDto.*;
import com.example.ngrxcrud.api.model.*;
import com.example.ngrxcrud.api.repository.ApprovalLimitRepository;
import com.example.ngrxcrud.api.repository.RoleRepository;
import com.example.ngrxcrud.api.repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ApprovalLimitService {

    private final ApprovalLimitRepository approvalLimitRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final AuditService auditService;

    /**
     * Resolves the effective financial limit for a user on a given transaction type.
     * Hierarchy:
     * 1. SUPER_ADMIN -> Unlimited
     * 2. User-specific limit override
     * 3. Role-level default limit
     * 4. System default (Unrestricted unless configured)
     */
    public EffectiveLimit resolveEffectiveLimit(UUID userId, ApprovalTransactionType type) {
        if (userId == null) {
            return EffectiveLimit.builder()
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(null)
                    .isUnlimited(false)
                    .source("NONE")
                    .build();
        }

        User user = userRepository.findById(userId).orElse(null);
        if (user == null) {
            return EffectiveLimit.builder()
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(null)
                    .isUnlimited(false)
                    .source("NONE")
                    .build();
        }

        // 1. Super Admin is always unlimited
        if (user.getRole() != null && "SUPER_ADMIN".equalsIgnoreCase(user.getRole().getName())) {
            return EffectiveLimit.builder()
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(null)
                    .isUnlimited(true)
                    .source("SUPER_ADMIN")
                    .build();
        }

        // 2. User-specific override
        Optional<ApprovalLimit> userLimit = approvalLimitRepository.findByUserAndTransactionType(user, type);
        if (userLimit.isPresent()) {
            ApprovalLimit ul = userLimit.get();
            return EffectiveLimit.builder()
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(ul.getMaxAmount())
                    .isUnlimited(ul.isUnlimited())
                    .source("USER_OVERRIDE")
                    .build();
        }

        // 3. Role default limit
        if (user.getRole() != null) {
            Optional<ApprovalLimit> roleLimit = approvalLimitRepository.findByRoleAndTransactionType(user.getRole(), type);
            if (roleLimit.isPresent()) {
                ApprovalLimit rl = roleLimit.get();
                return EffectiveLimit.builder()
                        .transactionType(type)
                        .transactionTypeName(type.getDisplayName())
                        .transactionTypeDescription(type.getDescription())
                        .maxAmount(rl.getMaxAmount())
                        .isUnlimited(rl.isUnlimited())
                        .source("ROLE_DEFAULT")
                        .build();
            }
        }

        // 4. If no explicit limit configured, default to unrestricted
        return EffectiveLimit.builder()
                .transactionType(type)
                .transactionTypeName(type.getDisplayName())
                .transactionTypeDescription(type.getDescription())
                .maxAmount(null)
                .isUnlimited(true)
                .source("DEFAULT_UNRESTRICTED")
                .build();
    }

    /**
     * Validates that the user's financial mandate covers the transaction amount.
     * Throws HTTP 403 Forbidden with actionable details if exceeded.
     */
    public void validateLimit(UUID userId, ApprovalTransactionType type, BigDecimal amount, String entityId, String reference) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        EffectiveLimit effective = resolveEffectiveLimit(userId, type);
        if (effective.isUnlimited()) {
            return;
        }

        if (effective.getMaxAmount() != null && amount.compareTo(effective.getMaxAmount()) > 0) {
            String errorMsg = String.format(
                    "Approval limit exceeded: Transaction amount (ETB %,.2f) exceeds your authorized limit for %s (ETB %,.2f). Higher supervisory authorization is required.",
                    amount, type.getDisplayName(), effective.getMaxAmount()
            );

            log.warn("User {} exceeded limit for {}: attempted ETB {}, max allowed ETB {}",
                    userId, type, amount, effective.getMaxAmount());

            // Log security DoA violation to audit trail
            try {
                User user = userRepository.findById(userId).orElse(null);
                String username = user != null ? user.getUsername() : "UNKNOWN";
                String fullName = user != null ? user.getFullName() : "Unknown User";

                auditService.logFull(
                        userId,
                        username,
                        fullName,
                        "APPROVAL_LIMIT_EXCEEDED",
                        "SECURITY_DOA",
                        type.name(),
                        entityId,
                        errorMsg + (reference != null ? " [Ref: " + reference + "]" : ""),
                        null,
                        String.format("attemptedAmount=%.2f, authorizedLimit=%.2f, limitSource=%s",
                                amount.doubleValue(), effective.getMaxAmount().doubleValue(), effective.getSource()),
                        "FAILED",
                        null
                );
            } catch (Exception e) {
                log.error("Failed to log approval limit violation to audit trail", e);
            }

            throw new ResponseStatusException(HttpStatus.FORBIDDEN, errorMsg);
        }
    }

    public void validateLimit(UUID userId, ApprovalTransactionType type, Double amount, String entityId, String reference) {
        if (amount != null) {
            validateLimit(userId, type, BigDecimal.valueOf(amount), entityId, reference);
        }
    }

    // ─── Querying & Setting Limits ──────────────────────────────────────────

    public List<LimitItem> getRoleLimits(UUID roleId) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));
        Map<ApprovalTransactionType, ApprovalLimit> existingMap = approvalLimitRepository.findByRoleId(roleId).stream()
                .collect(Collectors.toMap(ApprovalLimit::getTransactionType, l -> l, (a, b) -> a));

        return Arrays.stream(ApprovalTransactionType.values()).map(type -> {
            ApprovalLimit al = existingMap.get(type);
            return LimitItem.builder()
                    .id(al != null ? al.getId() : null)
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(al != null ? al.getMaxAmount() : null)
                    .isUnlimited(al != null ? al.isUnlimited() : true)
                    .currency(al != null && al.getCurrency() != null ? al.getCurrency() : "ETB")
                    .notes(al != null ? al.getNotes() : null)
                    .build();
        }).toList();
    }

    @Transactional
    public List<LimitItem> setRoleLimits(UUID roleId, List<LimitItem> limits) {
        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role not found"));

        approvalLimitRepository.deleteByRoleId(roleId);

        if (limits != null) {
            for (LimitItem item : limits) {
                if (item.getTransactionType() != null) {
                    ApprovalLimit limit = ApprovalLimit.builder()
                            .role(role)
                            .transactionType(item.getTransactionType())
                            .maxAmount(item.isUnlimited() ? null : item.getMaxAmount())
                            .isUnlimited(item.isUnlimited())
                            .currency(item.getCurrency() != null ? item.getCurrency() : "ETB")
                            .notes(item.getNotes())
                            .build();
                    approvalLimitRepository.save(limit);
                }
            }
        }

        return getRoleLimits(roleId);
    }

    public List<LimitItem> getUserLimits(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Map<ApprovalTransactionType, ApprovalLimit> existingMap = approvalLimitRepository.findByUserId(userId).stream()
                .collect(Collectors.toMap(ApprovalLimit::getTransactionType, l -> l, (a, b) -> a));

        return Arrays.stream(ApprovalTransactionType.values()).map(type -> {
            ApprovalLimit al = existingMap.get(type);
            return LimitItem.builder()
                    .id(al != null ? al.getId() : null)
                    .transactionType(type)
                    .transactionTypeName(type.getDisplayName())
                    .transactionTypeDescription(type.getDescription())
                    .maxAmount(al != null ? al.getMaxAmount() : null)
                    .isUnlimited(al != null ? al.isUnlimited() : true)
                    .currency(al != null && al.getCurrency() != null ? al.getCurrency() : "ETB")
                    .notes(al != null ? al.getNotes() : null)
                    .build();
        }).toList();
    }

    @Transactional
    public List<LimitItem> setUserLimits(UUID userId, List<LimitItem> limits) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        approvalLimitRepository.deleteByUserId(userId);

        if (limits != null) {
            for (LimitItem item : limits) {
                if (item.getTransactionType() != null) {
                    ApprovalLimit limit = ApprovalLimit.builder()
                            .user(user)
                            .transactionType(item.getTransactionType())
                            .maxAmount(item.isUnlimited() ? null : item.getMaxAmount())
                            .isUnlimited(item.isUnlimited())
                            .currency(item.getCurrency() != null ? item.getCurrency() : "ETB")
                            .notes(item.getNotes())
                            .build();
                    approvalLimitRepository.save(limit);
                }
            }
        }

        return getUserLimits(userId);
    }

    @Transactional
    public void deleteUserLimits(UUID userId) {
        approvalLimitRepository.deleteByUserId(userId);
    }

    public List<EffectiveLimit> getUserEffectiveLimits(UUID userId) {
        return Arrays.stream(ApprovalTransactionType.values())
                .map(type -> resolveEffectiveLimit(userId, type))
                .toList();
    }

    public List<TransactionTypeInfo> getTransactionTypes() {
        return Arrays.stream(ApprovalTransactionType.values())
                .map(t -> {
                    String cat = "GENERAL";
                    if (t.name().startsWith("LOAN")) cat = "LOAN";
                    else if (t.name().startsWith("WITHDRAWAL")) cat = "WITHDRAWAL";
                    else if (t.name().startsWith("TRANSFER")) cat = "TRANSFER";
                    else if (t.name().startsWith("EXPENSE")) cat = "EXPENSE";
                    else if (t.name().startsWith("SHARE")) cat = "SHARE";

                    return TransactionTypeInfo.builder()
                            .type(t.name())
                            .name(t.name())
                            .displayName(t.getDisplayName())
                            .description(t.getDescription())
                            .defaultCategory(cat)
                            .build();
                })
                .toList();
    }
}
