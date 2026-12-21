package com.settleup.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(
    name = "expense_splits",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_expense_split_user",
            columnNames = {"expense_id", "user_id"}
        )
    },
    indexes = {
        @Index(name = "idx_expense_splits_user", columnList = "user_id")
    }
)
public class ExpenseSplit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "expense_id", nullable = false)
    private Expense expense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "share_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(precision = 7, scale = 4)
    private BigDecimal percentage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public ExpenseSplit() {
    }

    public ExpenseSplit(
            Expense expense,
            User user,
            BigDecimal shareAmount,
            BigDecimal percentage) {
        this.expense = expense;
        this.user = user;
        this.shareAmount = shareAmount;
        this.percentage = percentage;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Expense getExpense() {
        return expense;
    }

    public void setExpense(Expense expense) {
        this.expense = expense;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public BigDecimal getShareAmount() {
        return shareAmount;
    }

    public void setShareAmount(BigDecimal shareAmount) {
        this.shareAmount = shareAmount;
    }

    public BigDecimal getPercentage() {
        return percentage;
    }

    public void setPercentage(BigDecimal percentage) {
        this.percentage = percentage;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
