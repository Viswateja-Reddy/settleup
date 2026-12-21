package com.settleup.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.settleup.entity.Expense;

public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    @Query("""
            SELECT DISTINCT e FROM Expense e
            JOIN FETCH e.paidBy
            JOIN FETCH e.createdBy
            LEFT JOIN FETCH e.splits s
            LEFT JOIN FETCH s.user
            WHERE e.group.id = :groupId
            ORDER BY e.createdAt DESC, e.id DESC
            """)
    List<Expense> findAllWithDetailsByGroupId(@Param("groupId") Long groupId);

    @Query("""
            SELECT e FROM Expense e
            JOIN FETCH e.paidBy
            JOIN FETCH e.createdBy
            LEFT JOIN FETCH e.splits s
            LEFT JOIN FETCH s.user
            WHERE e.id = :expenseId AND e.group.id = :groupId
            """)
    Optional<Expense> findWithDetailsByIdAndGroupId(
            @Param("expenseId") Long expenseId,
            @Param("groupId") Long groupId);

    List<Expense> findAllByGroup_Id(Long groupId);
}
