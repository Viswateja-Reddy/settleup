package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.BalanceStatus;
import com.settleup.dto.GroupBalancesResponse;
import com.settleup.dto.PersonalBalancesResponse;
import com.settleup.entity.Expense;
import com.settleup.entity.ExpenseSplit;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.Settlement;
import com.settleup.entity.SettlementStatus;
import com.settleup.entity.SplitType;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.ExpenseSplitRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.SettlementRepository;
import com.settleup.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class BalanceServiceTest {

    @Mock
    private GroupRepository groupRepository;
    @Mock
    private GroupMemberRepository groupMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private ExpenseSplitRepository expenseSplitRepository;
    @Mock
    private SettlementRepository settlementRepository;

    private BalanceService balanceService;

    private User userA;
    private User userB;
    private Group group;

    @BeforeEach
    void setUp() {
        balanceService = new BalanceService(
                groupRepository,
                groupMemberRepository,
                userRepository,
                expenseRepository,
                expenseSplitRepository,
                settlementRepository
        );
        userA = new User("Alice", "a@test.com", "hash");
        userA.setId(1L);
        userB = new User("Bob", "b@test.com", "hash");
        userB.setId(2L);
        group = new Group("Home", "Home expenses", userA);
        ReflectionTestUtils.setField(group, "id", 10L);
    }

    @Test
    void getGroupBalances_withExpenseAndSettlement_shouldComputeNetZeroSum() {
        when(userRepository.findByEmail("a@test.com")).thenReturn(Optional.of(userA));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 1L)).thenReturn(true);
        when(groupMemberRepository.findAllByGroup_Id(10L)).thenReturn(List.of(
                new GroupMember(group, userA, GroupRole.ADMIN),
                new GroupMember(group, userB, GroupRole.MEMBER)
        ));

        Expense expense = new Expense("Groceries", new BigDecimal("600.00"), group, userA, userA, "Food", SplitType.EQUAL);
        ExpenseSplit splitA = new ExpenseSplit(expense, userA, new BigDecimal("300.00"), null);
        ExpenseSplit splitB = new ExpenseSplit(expense, userB, new BigDecimal("300.00"), null);

        Settlement settlement = new Settlement(
                group, userB, userA, userB, new BigDecimal("100.00"), SettlementStatus.COMPLETED, "Partial", null
        );

        when(expenseRepository.findAllByGroup_Id(10L)).thenReturn(List.of(expense));
        when(expenseSplitRepository.findAllByExpense_Group_Id(10L)).thenReturn(List.of(splitA, splitB));
        when(settlementRepository.findAllByGroup_IdAndStatus(10L, SettlementStatus.COMPLETED))
                .thenReturn(List.of(settlement));

        GroupBalancesResponse res = balanceService.getGroupBalances(10L, "a@test.com");

        assertEquals(new BigDecimal("600.00"), res.totalGroupExpenses());
        assertEquals(new BigDecimal("200.00"), res.balances().get(0).netBalance());
        assertEquals(BalanceStatus.GETS_BACK, res.balances().get(0).status());
        assertEquals(new BigDecimal("-200.00"), res.balances().get(1).netBalance());
        assertEquals(BalanceStatus.OWES, res.balances().get(1).status());
    }

    @Test
    void getMyBalances_shouldAggregateAcrossGroups() {
        when(userRepository.findByEmail("a@test.com")).thenReturn(Optional.of(userA));
        when(groupMemberRepository.findAllByUser_Id(1L))
                .thenReturn(List.of(new GroupMember(group, userA, GroupRole.ADMIN)));
        when(groupMemberRepository.findAllByGroup_Id(10L)).thenReturn(List.of(
                new GroupMember(group, userA, GroupRole.ADMIN),
                new GroupMember(group, userB, GroupRole.MEMBER)
        ));

        Expense expense = new Expense("Dinner", new BigDecimal("200.00"), group, userA, userA, "Food", SplitType.EQUAL);
        when(expenseRepository.findAllByGroup_Id(10L)).thenReturn(List.of(expense));
        when(expenseSplitRepository.findAllByExpense_Group_Id(10L)).thenReturn(List.of(
                new ExpenseSplit(expense, userA, new BigDecimal("100.00"), null),
                new ExpenseSplit(expense, userB, new BigDecimal("100.00"), null)
        ));
        when(settlementRepository.findAllByGroup_IdAndStatus(10L, SettlementStatus.COMPLETED)).thenReturn(List.of());

        PersonalBalancesResponse res = balanceService.getMyBalances("a@test.com");

        assertEquals(new BigDecimal("100.00"), res.totalNetBalance());
        assertEquals(new BigDecimal("100.00"), res.totalReceivable());
        assertEquals(new BigDecimal("0.00"), res.totalOwed());
    }

    @Test
    void getGroupBalances_nonMember_shouldThrowForbidden() {
        when(userRepository.findByEmail("b@test.com")).thenReturn(Optional.of(userB));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(false);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> balanceService.getGroupBalances(10L, "b@test.com"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
