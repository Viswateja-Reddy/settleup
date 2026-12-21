package com.settleup.repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.settleup.entity.Expense;
import com.settleup.entity.SplitType;

import jakarta.persistence.criteria.Predicate;

public final class ExpenseSpecification {

    private ExpenseSpecification() {
    }

    public static Specification<Expense> filter(
            Long groupId,
            String description,
            Long paidByUserId,
            SplitType splitType,
            String category,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            Instant startDate,
            Instant endDate) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("group").get("id"), groupId));

            if (description != null && !description.isBlank()) {
                predicates.add(cb.like(
                        cb.lower(root.get("description")),
                        "%" + description.trim().toLowerCase() + "%"
                ));
            }
            if (paidByUserId != null) {
                predicates.add(cb.equal(root.get("paidBy").get("id"), paidByUserId));
            }
            if (splitType != null) {
                predicates.add(cb.equal(root.get("splitType"), splitType));
            }
            if (category != null && !category.isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("category")),
                        category.trim().toLowerCase()
                ));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
