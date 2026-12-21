package com.settleup.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;

@Entity
@Table(
    name = "recurring_expense_participants",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_recurring_participant",
            columnNames = {"recurring_expense_id", "user_id"}
        )
    }
)
public class RecurringExpenseParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recurring_expense_id", nullable = false)
    private RecurringExpense recurringExpense;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "share_amount", precision = 19, scale = 2)
    private BigDecimal shareAmount;

    @Column(precision = 7, scale = 4)
    private BigDecimal percentage;

    public RecurringExpenseParticipant() {
    }

    public RecurringExpenseParticipant(
            RecurringExpense recurringExpense,
            User user,
            BigDecimal shareAmount,
            BigDecimal percentage) {
        this.recurringExpense = recurringExpense;
        this.user = user;
        this.shareAmount = shareAmount;
        this.percentage = percentage;
    }

    public Long getId() { return id; }
    public RecurringExpense getRecurringExpense() { return recurringExpense; }
    public User getUser() { return user; }
    public BigDecimal getShareAmount() { return shareAmount; }
    public BigDecimal getPercentage() { return percentage; }
}
