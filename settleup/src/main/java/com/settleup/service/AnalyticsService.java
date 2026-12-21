package com.settleup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.entity.Expense;
import com.settleup.entity.Group;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;

@Service
public class AnalyticsService {

    public record CategorySpend(String category, BigDecimal totalAmount, long expenseCount) {
    }

    public record MonthlySpend(String month, BigDecimal totalAmount, long expenseCount) {
    }

    public record UserSpend(Long userId, String userName, BigDecimal totalPaid, long expenseCount) {
    }

    public record GroupAnalyticsResponse(
            Long groupId,
            String groupName,
            BigDecimal totalGroupSpending,
            long totalExpenseCount,
            CategorySpend highestSpendingCategory,
            List<CategorySpend> categoryBreakdown,
            List<MonthlySpend> monthlyTrends,
            List<UserSpend> userBreakdown
    ) {
    }

    private final ExpenseRepository expenseRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public AnalyticsService(
            ExpenseRepository expenseRepository,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public GroupAnalyticsResponse getGroupAnalytics(Long groupId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this group");
        }

        List<Expense> expenses = expenseRepository.findAllWithDetailsByGroupId(groupId);
        BigDecimal totalSpending = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

        Map<String, BigDecimal> categoryTotals = new LinkedHashMap<>();
        Map<String, Long> categoryCounts = new LinkedHashMap<>();

        Map<YearMonth, BigDecimal> monthlyTotals = new LinkedHashMap<>();
        Map<YearMonth, Long> monthlyCounts = new LinkedHashMap<>();

        Map<Long, User> payers = new LinkedHashMap<>();
        Map<Long, BigDecimal> userTotals = new LinkedHashMap<>();
        Map<Long, Long> userCounts = new LinkedHashMap<>();

        for (Expense e : expenses) {
            BigDecimal amt = e.getAmount().setScale(2, RoundingMode.UNNECESSARY);
            totalSpending = totalSpending.add(amt);

            String cat = (e.getCategory() == null || e.getCategory().isBlank())
                    ? "Uncategorized" : e.getCategory();
            categoryTotals.merge(cat, amt, BigDecimal::add);
            categoryCounts.merge(cat, 1L, Long::sum);

            YearMonth ym = YearMonth.from(e.getCreatedAt().atOffset(ZoneOffset.UTC));
            monthlyTotals.merge(ym, amt, BigDecimal::add);
            monthlyCounts.merge(ym, 1L, Long::sum);

            User payer = e.getPaidBy();
            payers.putIfAbsent(payer.getId(), payer);
            userTotals.merge(payer.getId(), amt, BigDecimal::add);
            userCounts.merge(payer.getId(), 1L, Long::sum);
        }

        List<CategorySpend> categoryBreakdown = categoryTotals.entrySet().stream()
                .map(entry -> new CategorySpend(
                        entry.getKey(),
                        entry.getValue(),
                        categoryCounts.getOrDefault(entry.getKey(), 0L)
                ))
                .sorted(Comparator.comparing(CategorySpend::totalAmount).reversed())
                .toList();

        CategorySpend highestCategory = categoryBreakdown.isEmpty() ? null : categoryBreakdown.get(0);

        List<MonthlySpend> monthlyTrends = monthlyTotals.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new MonthlySpend(
                        entry.getKey().toString(),
                        entry.getValue(),
                        monthlyCounts.getOrDefault(entry.getKey(), 0L)
                ))
                .toList();

        List<UserSpend> userBreakdown = userTotals.entrySet().stream()
                .map(entry -> new UserSpend(
                        entry.getKey(),
                        payers.get(entry.getKey()).getName(),
                        entry.getValue(),
                        userCounts.getOrDefault(entry.getKey(), 0L)
                ))
                .sorted(Comparator.comparing(UserSpend::totalPaid).reversed())
                .toList();

        return new GroupAnalyticsResponse(
                group.getId(),
                group.getName(),
                totalSpending,
                expenses.size(),
                highestCategory,
                categoryBreakdown,
                monthlyTrends,
                userBreakdown
        );
    }
}
