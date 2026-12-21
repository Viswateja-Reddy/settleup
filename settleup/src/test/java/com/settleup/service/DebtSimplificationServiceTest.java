package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.settleup.dto.BalanceStatus;
import com.settleup.dto.MemberBalanceResponse;
import com.settleup.dto.SuggestedPaymentResponse;

class DebtSimplificationServiceTest {

    private DebtSimplificationService service;

    @BeforeEach
    void setUp() {
        service = new DebtSimplificationService(null, null, null, null);
    }

    @Test
    void scenario1_oneCreditorTwoDebtors() {
        List<MemberBalanceResponse> balances = List.of(
                balance(1L, "A", "600.00"),
                balance(2L, "B", "-300.00"),
                balance(3L, "C", "-300.00")
        );

        List<SuggestedPaymentResponse> payments = service.computeGreedySimplifiedPayments(balances);
        assertEquals(2, payments.size());
        assertDebtsSettled(balances, payments);
    }

    @Test
    void scenario2_twoCreditorsTwoDebtors() {
        List<MemberBalanceResponse> balances = List.of(
                balance(1L, "A", "500.00"),
                balance(2L, "B", "300.00"),
                balance(3L, "C", "-400.00"),
                balance(4L, "D", "-400.00")
        );

        List<SuggestedPaymentResponse> payments = service.computeGreedySimplifiedPayments(balances);
        assertTrue(payments.size() <= 3);
        assertDebtsSettled(balances, payments);
    }

    @Test
    void scenario3_oneCreditorThreeDebtors() {
        List<MemberBalanceResponse> balances = List.of(
                balance(1L, "A", "1000.00"),
                balance(2L, "B", "-250.00"),
                balance(3L, "C", "-250.00"),
                balance(4L, "D", "-500.00")
        );

        List<SuggestedPaymentResponse> payments = service.computeGreedySimplifiedPayments(balances);
        assertEquals(3, payments.size());
        assertDebtsSettled(balances, payments);
    }

    @Test
    void scenario4_allZero_shouldReturnEmpty() {
        List<MemberBalanceResponse> balances = List.of(
                balance(1L, "A", "0.00"),
                balance(2L, "B", "0.00")
        );

        List<SuggestedPaymentResponse> payments = service.computeGreedySimplifiedPayments(balances);
        assertTrue(payments.isEmpty());
    }

    @Test
    void scenario5_decimalAmounts_shouldSettleExactPaise() {
        List<MemberBalanceResponse> balances = List.of(
                balance(1L, "A", "666.66"),
                balance(2L, "B", "-333.33"),
                balance(3L, "C", "-333.33")
        );

        List<SuggestedPaymentResponse> payments = service.computeGreedySimplifiedPayments(balances);
        assertEquals(2, payments.size());
        assertDebtsSettled(balances, payments);
    }

    private MemberBalanceResponse balance(Long id, String name, String net) {
        BigDecimal bd = new BigDecimal(net);
        BalanceStatus status = bd.compareTo(BigDecimal.ZERO) > 0
                ? BalanceStatus.GETS_BACK
                : (bd.compareTo(BigDecimal.ZERO) < 0 ? BalanceStatus.OWES : BalanceStatus.SETTLED);
        return new MemberBalanceResponse(
                id, name, name + "@test.com",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                bd, status
        );
    }

    private void assertDebtsSettled(
            List<MemberBalanceResponse> originalBalances,
            List<SuggestedPaymentResponse> payments) {

        Map<Long, BigDecimal> remaining = new HashMap<>();
        for (MemberBalanceResponse b : originalBalances) {
            remaining.put(b.userId(), b.netBalance());
        }
        for (SuggestedPaymentResponse p : payments) {
            assertTrue(p.amount().compareTo(BigDecimal.ZERO) > 0);
            remaining.merge(p.fromUserId(), p.amount(), BigDecimal::add);
            remaining.merge(p.toUserId(), p.amount().negate(), BigDecimal::add);
        }
        for (BigDecimal val : remaining.values()) {
            assertEquals(0, BigDecimal.ZERO.compareTo(val));
        }
    }
}
