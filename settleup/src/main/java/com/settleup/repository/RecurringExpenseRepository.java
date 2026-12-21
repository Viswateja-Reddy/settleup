package com.settleup.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.RecurringExpense;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, Long> {

    List<RecurringExpense> findAllByGroup_IdOrderByCreatedAtDesc(Long groupId);

    Optional<RecurringExpense> findByIdAndGroup_Id(Long id, Long groupId);

    List<RecurringExpense> findAllByActiveTrueAndNextExecutionDateLessThanEqual(LocalDate date);
}
