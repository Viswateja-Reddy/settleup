package com.settleup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.ExpenseParticipantRequest;
import com.settleup.entity.SplitType;

@Component
public class ExpenseSplitCalculator {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");

    public record CalculatedSplit(
            Long userId,
            BigDecimal shareAmount,
            BigDecimal percentage
    ) {
    }

    public BigDecimal normalizeMonetaryAmount(BigDecimal amount, String fieldName) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be greater than zero"
            );
        }
        BigDecimal stripped = amount.stripTrailingZeros();
        if (stripped.scale() > 2) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " cannot have more than 2 decimal places"
            );
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public List<CalculatedSplit> calculate(
            BigDecimal rawAmount,
            SplitType splitType,
            List<ExpenseParticipantRequest> participants) {

        if (splitType == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Split type is required");
        }
        if (participants == null || participants.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one participant is required");
        }

        BigDecimal totalAmount = normalizeMonetaryAmount(rawAmount, "Expense amount");
        validateNoDuplicateParticipants(participants);

        return switch (splitType) {
            case EQUAL -> calculateEqual(totalAmount, participants);
            case EXACT -> calculateExact(totalAmount, participants);
            case PERCENTAGE -> calculatePercentage(totalAmount, participants);
        };
    }

    private void validateNoDuplicateParticipants(List<ExpenseParticipantRequest> participants) {
        Set<Long> seen = new HashSet<>();
        for (ExpenseParticipantRequest participant : participants) {
            if (participant.userId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Participant userId is required");
            }
            if (!seen.add(participant.userId())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Duplicate participant userId: " + participant.userId()
                );
            }
        }
    }

    private List<CalculatedSplit> calculateEqual(
            BigDecimal totalAmount,
            List<ExpenseParticipantRequest> participants) {

        long totalPaise = totalAmount.movePointRight(2).longValueExact();
        int count = participants.size();
        long basePaise = totalPaise / count;
        int remainder = (int) (totalPaise % count);

        List<CalculatedSplit> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            long sharePaise = basePaise + (i < remainder ? 1 : 0);
            BigDecimal share = BigDecimal.valueOf(sharePaise, 2);
            result.add(new CalculatedSplit(participants.get(i).userId(), share, null));
        }
        return result;
    }

    private List<CalculatedSplit> calculateExact(
            BigDecimal totalAmount,
            List<ExpenseParticipantRequest> participants) {

        List<CalculatedSplit> result = new ArrayList<>(participants.size());
        BigDecimal sum = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

        for (ExpenseParticipantRequest p : participants) {
            if (p.shareAmount() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "shareAmount is required for EXACT split (userId: " + p.userId() + ")"
                );
            }
            if (p.shareAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "shareAmount cannot be negative (userId: " + p.userId() + ")"
                );
            }
            if (p.shareAmount().stripTrailingZeros().scale() > 2) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "shareAmount cannot have more than 2 decimal places (userId: " + p.userId() + ")"
                );
            }
            BigDecimal share = p.shareAmount().setScale(2, RoundingMode.UNNECESSARY);
            sum = sum.add(share);
            result.add(new CalculatedSplit(p.userId(), share, null));
        }

        if (sum.compareTo(totalAmount) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Sum of exact shares (" + sum + ") must equal expense amount (" + totalAmount + ")"
            );
        }
        return result;
    }

    private List<CalculatedSplit> calculatePercentage(
            BigDecimal totalAmount,
            List<ExpenseParticipantRequest> participants) {

        BigDecimal totalPercentage = BigDecimal.ZERO;
        List<BigDecimal> percentages = new ArrayList<>(participants.size());

        for (ExpenseParticipantRequest p : participants) {
            if (p.percentage() == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "percentage is required for PERCENTAGE split (userId: " + p.userId() + ")"
                );
            }
            if (p.percentage().compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "percentage cannot be negative (userId: " + p.userId() + ")"
                );
            }
            if (p.percentage().stripTrailingZeros().scale() > 4) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "percentage cannot have more than 4 decimal places"
                );
            }
            percentages.add(p.percentage());
            totalPercentage = totalPercentage.add(p.percentage());
        }

        if (totalPercentage.compareTo(ONE_HUNDRED) != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total percentage (" + totalPercentage + ") must equal 100"
            );
        }

        // Convert totalAmount to paise, compute exact fractional paise per participant,
        // floor to integer paise, then distribute remaining paise by largest remainder.
        BigDecimal totalPaiseBd = totalAmount.movePointRight(2);
        int n = participants.size();
        long[] flooredPaise = new long[n];
        BigDecimal[] remainders = new BigDecimal[n];
        long allocatedPaise = 0;

        for (int i = 0; i < n; i++) {
            BigDecimal exactPaise = totalPaiseBd
                    .multiply(percentages.get(i))
                    .divide(ONE_HUNDRED, 10, RoundingMode.DOWN);
            long floored = exactPaise.longValue();
            flooredPaise[i] = floored;
            remainders[i] = exactPaise.subtract(BigDecimal.valueOf(floored));
            allocatedPaise += floored;
        }

        long leftoverPaise = totalPaiseBd.longValueExact() - allocatedPaise;
        if (leftoverPaise > 0) {
            List<Integer> indices = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                indices.add(i);
            }
            // Sort descending by fractional remainder; tie-break by original order
            indices.sort(Comparator.<Integer, BigDecimal>comparing(i -> remainders[i]).reversed()
                    .thenComparingInt(i -> i));
            for (int k = 0; k < leftoverPaise; k++) {
                flooredPaise[indices.get(k)] += 1;
            }
        }

        List<CalculatedSplit> result = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            BigDecimal share = BigDecimal.valueOf(flooredPaise[i], 2);
            BigDecimal pct = percentages.get(i).setScale(4, RoundingMode.UNNECESSARY);
            result.add(new CalculatedSplit(participants.get(i).userId(), share, pct));
        }
        return result;
    }
}
