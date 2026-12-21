package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.ExpenseParticipantRequest;
import com.settleup.entity.SplitType;
import com.settleup.service.ExpenseSplitCalculator.CalculatedSplit;

class ExpenseSplitCalculatorTest {

    private ExpenseSplitCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new ExpenseSplitCalculator();
    }

    @Test
    void equalSplit_1200Among3_shouldBe400Each() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("1200.00"),
                SplitType.EQUAL,
                List.of(
                        new ExpenseParticipantRequest(1L, null, null),
                        new ExpenseParticipantRequest(2L, null, null),
                        new ExpenseParticipantRequest(3L, null, null)
                )
        );

        assertEquals(new BigDecimal("400.00"), splits.get(0).shareAmount());
        assertEquals(new BigDecimal("400.00"), splits.get(1).shareAmount());
        assertEquals(new BigDecimal("400.00"), splits.get(2).shareAmount());
        assertEquals(new BigDecimal("1200.00"), sum(splits));
    }

    @Test
    void equalSplit_1000Among3_shouldDistributeLeftoverPaisaDeterministically() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("1000.00"),
                SplitType.EQUAL,
                List.of(
                        new ExpenseParticipantRequest(1L, null, null),
                        new ExpenseParticipantRequest(2L, null, null),
                        new ExpenseParticipantRequest(3L, null, null)
                )
        );

        assertEquals(new BigDecimal("333.34"), splits.get(0).shareAmount());
        assertEquals(new BigDecimal("333.33"), splits.get(1).shareAmount());
        assertEquals(new BigDecimal("333.33"), splits.get(2).shareAmount());
        assertEquals(new BigDecimal("1000.00"), sum(splits));
    }

    @Test
    void equalSplit_10Among6_shouldSumExactlyTo10() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("10.00"),
                SplitType.EQUAL,
                List.of(
                        new ExpenseParticipantRequest(1L, null, null),
                        new ExpenseParticipantRequest(2L, null, null),
                        new ExpenseParticipantRequest(3L, null, null),
                        new ExpenseParticipantRequest(4L, null, null),
                        new ExpenseParticipantRequest(5L, null, null),
                        new ExpenseParticipantRequest(6L, null, null)
                )
        );

        assertEquals(new BigDecimal("1.67"), splits.get(0).shareAmount());
        assertEquals(new BigDecimal("1.67"), splits.get(1).shareAmount());
        assertEquals(new BigDecimal("1.67"), splits.get(2).shareAmount());
        assertEquals(new BigDecimal("1.67"), splits.get(3).shareAmount());
        assertEquals(new BigDecimal("1.66"), splits.get(4).shareAmount());
        assertEquals(new BigDecimal("1.66"), splits.get(5).shareAmount());
        assertEquals(new BigDecimal("10.00"), sum(splits));
    }

    @Test
    void exactSplit_valid_shouldSucceed() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("1000.00"),
                SplitType.EXACT,
                List.of(
                        new ExpenseParticipantRequest(1L, new BigDecimal("500.00"), null),
                        new ExpenseParticipantRequest(2L, new BigDecimal("300.00"), null),
                        new ExpenseParticipantRequest(3L, new BigDecimal("200.00"), null)
                )
        );

        assertEquals(new BigDecimal("500.00"), splits.get(0).shareAmount());
        assertEquals(new BigDecimal("300.00"), splits.get(1).shareAmount());
        assertEquals(new BigDecimal("200.00"), splits.get(2).shareAmount());
        assertEquals(new BigDecimal("1000.00"), sum(splits));
    }

    @Test
    void exactSplit_incorrectTotal_shouldThrowBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                calculator.calculate(
                        new BigDecimal("1000.00"),
                        SplitType.EXACT,
                        List.of(
                                new ExpenseParticipantRequest(1L, new BigDecimal("500.00"), null),
                                new ExpenseParticipantRequest(2L, new BigDecimal("300.00"), null)
                        )
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void percentageSplit_50_30_20_shouldSucceed() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("1000.00"),
                SplitType.PERCENTAGE,
                List.of(
                        new ExpenseParticipantRequest(1L, null, new BigDecimal("50")),
                        new ExpenseParticipantRequest(2L, null, new BigDecimal("30")),
                        new ExpenseParticipantRequest(3L, null, new BigDecimal("20"))
                )
        );

        assertEquals(new BigDecimal("500.00"), splits.get(0).shareAmount());
        assertEquals(new BigDecimal("300.00"), splits.get(1).shareAmount());
        assertEquals(new BigDecimal("200.00"), splits.get(2).shareAmount());
        assertEquals(new BigDecimal("1000.00"), sum(splits));
    }

    @Test
    void percentageSplit_decimalPercentages_shouldSumExactlyToAmount() {
        List<CalculatedSplit> splits = calculator.calculate(
                new BigDecimal("100.01"),
                SplitType.PERCENTAGE,
                List.of(
                        new ExpenseParticipantRequest(1L, null, new BigDecimal("33.33")),
                        new ExpenseParticipantRequest(2L, null, new BigDecimal("33.33")),
                        new ExpenseParticipantRequest(3L, null, new BigDecimal("33.34"))
                )
        );

        assertEquals(new BigDecimal("100.01"), sum(splits));
    }

    @Test
    void percentageSplit_not100_shouldThrowBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                calculator.calculate(
                        new BigDecimal("1000.00"),
                        SplitType.PERCENTAGE,
                        List.of(
                                new ExpenseParticipantRequest(1L, null, new BigDecimal("50")),
                                new ExpenseParticipantRequest(2L, null, new BigDecimal("40"))
                        )
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void zeroOrNegativeAmount_shouldThrowBadRequest() {
        assertThrows(ResponseStatusException.class, () ->
                calculator.calculate(
                        BigDecimal.ZERO,
                        SplitType.EQUAL,
                        List.of(new ExpenseParticipantRequest(1L, null, null))
                )
        );
        assertThrows(ResponseStatusException.class, () ->
                calculator.calculate(
                        new BigDecimal("-50.00"),
                        SplitType.EQUAL,
                        List.of(new ExpenseParticipantRequest(1L, null, null))
                )
        );
    }

    @Test
    void duplicateParticipants_shouldThrowBadRequest() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
                calculator.calculate(
                        new BigDecimal("100.00"),
                        SplitType.EQUAL,
                        List.of(
                                new ExpenseParticipantRequest(1L, null, null),
                                new ExpenseParticipantRequest(1L, null, null)
                        )
                )
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    private BigDecimal sum(List<CalculatedSplit> splits) {
        return splits.stream()
                .map(CalculatedSplit::shareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
