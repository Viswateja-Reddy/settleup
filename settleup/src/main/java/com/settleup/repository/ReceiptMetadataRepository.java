package com.settleup.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.settleup.entity.ReceiptMetadata;

public interface ReceiptMetadataRepository extends JpaRepository<ReceiptMetadata, Long> {

    Optional<ReceiptMetadata> findByExpense_Id(Long expenseId);
}
