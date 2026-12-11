package com.example.ngrxcrud.api.repository;

import com.example.ngrxcrud.api.model.ShareHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ShareHistoryRepository extends JpaRepository<ShareHistory, UUID> {
    List<ShareHistory> findByMemberId(UUID memberId);
    List<ShareHistory> findByMemberIdAndEndDateIsNull(UUID memberId);
    List<ShareHistory> findByTargetId(UUID targetId);

    List<ShareHistory> findByMemberIdAndTargetIdAndEndDateIsNullOrderByStartDateAsc(UUID memberId, UUID targetId);

    @Modifying
    @Query("DELETE FROM ShareHistory h WHERE h.targetId = :targetId")
    void deleteByTargetId(UUID targetId);

    @Modifying
    @Query("UPDATE ShareHistory h SET h.endDate = :endDate WHERE h.memberId = :memberId AND h.endDate IS NULL")
    void closeAllForMember(UUID memberId, Long endDate);

    @Modifying
    @Query("UPDATE ShareHistory h SET h.endDate = null WHERE h.memberId = :memberId AND h.endDate = :endDate")
    void reopenAllForMember(UUID memberId, Long endDate);

    @Modifying
    @Query("UPDATE ShareHistory h SET h.endDate = null WHERE h.memberId = :memberId AND h.targetId IN :targetIds AND h.endDate = :endDate")
    void reopenForTargets(UUID memberId, List<UUID> targetIds, Long endDate);
}
