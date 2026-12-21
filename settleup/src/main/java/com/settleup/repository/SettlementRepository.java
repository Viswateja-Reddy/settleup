package com.settleup.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.settleup.entity.Settlement;
import com.settleup.entity.SettlementStatus;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

    @Query("""
            SELECT s FROM Settlement s
            JOIN FETCH s.paidBy
            JOIN FETCH s.paidTo
            JOIN FETCH s.createdBy
            WHERE s.group.id = :groupId
            ORDER BY s.createdAt DESC, s.id DESC
            """)
    List<Settlement> findAllWithDetailsByGroupId(@Param("groupId") Long groupId);

    Page<Settlement> findAllByGroup_Id(Long groupId, Pageable pageable);

    List<Settlement> findAllByGroup_IdAndStatus(Long groupId, SettlementStatus status);

    Optional<Settlement> findByGroup_IdAndPaidBy_IdAndIdempotencyKey(
            Long groupId, Long paidByUserId, String idempotencyKey);
}
