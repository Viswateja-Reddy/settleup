package com.settleup.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.ExpenseSplit;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {

    List<ExpenseSplit> findAllByExpense_Id(Long expenseId);

    List<ExpenseSplit> findAllByExpense_Group_Id(Long groupId);

    List<ExpenseSplit> findAllByUser_Id(Long userId);
}
