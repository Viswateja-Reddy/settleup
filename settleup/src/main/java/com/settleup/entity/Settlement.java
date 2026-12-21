package com.settleup.entity;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.*;

@Entity
@Table(
    name = "settlements",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_settlement_idempotency",
            columnNames = {"group_id", "paid_by_user_id", "idempotency_key"}
        )
    },
    indexes = {
        @Index(name = "idx_settlements_group_created", columnList = "group_id, created_at"),
        @Index(name = "idx_settlements_paid_by", columnList = "paid_by_user_id"),
        @Index(name = "idx_settlements_paid_to", columnList = "paid_to_user_id")
    }
)
public class Settlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private Group group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paid_by_user_id", nullable = false)
    private User paidBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "paid_to_user_id", nullable = false)
    private User paidTo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SettlementStatus status;

    @Column(length = 255)
    private String note;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public Settlement() {
    }

    public Settlement(
            Group group,
            User paidBy,
            User paidTo,
            User createdBy,
            BigDecimal amount,
            SettlementStatus status,
            String note,
            String idempotencyKey) {
        this.group = group;
        this.paidBy = paidBy;
        this.paidTo = paidTo;
        this.createdBy = createdBy;
        this.amount = amount;
        this.status = status;
        this.note = note;
        this.idempotencyKey = idempotencyKey;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Group getGroup() {
        return group;
    }

    public User getPaidBy() {
        return paidBy;
    }

    public User getPaidTo() {
        return paidTo;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public SettlementStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
