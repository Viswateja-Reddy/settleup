package com.settleup.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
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

import com.settleup.dto.ExpenseParticipantRequest;
import com.settleup.dto.ExpenseRequest;
import com.settleup.dto.ExpenseResponse;
import com.settleup.entity.Expense;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.SplitType;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.ReceiptMetadataRepository;
import com.settleup.repository.UserRepository;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
class ExpenseServiceTest {

    @Mock
    private ExpenseRepository expenseRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private GroupMemberRepository groupMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrencyService currencyService;
    @Mock
    private ReceiptMetadataRepository receiptMetadataRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private EntityManager entityManager;

    private ExpenseSplitCalculator splitCalculator;
    private ExpenseService expenseService;

    private User user1;
    private User user2;
    private User outsider;
    private Group group;

    @BeforeEach
    void setUp() {
        splitCalculator = new ExpenseSplitCalculator();
        expenseService = new ExpenseService(
                expenseRepository,
                groupRepository,
                groupMemberRepository,
                userRepository,
                splitCalculator,
                currencyService,
                receiptMetadataRepository,
                notificationService,
                entityManager
        );

        user1 = new User("User 1", "u1@test.com", "hash");
        user1.setId(1L);
        user2 = new User("User 2", "u2@test.com", "hash");
        user2.setId(2L);
        outsider = new User("Outsider", "out@test.com", "hash");
        outsider.setId(3L);
        group = new Group("Trip", "Trip group", user1);
        ReflectionTestUtils.setField(group, "id", 10L);
    }

    @Test
    void createExpense_validEqualSplit_shouldSaveAndNotify() {
        when(userRepository.findByEmail("u1@test.com")).thenReturn(Optional.of(user1));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(new GroupMember(group, user1, GroupRole.ADMIN)));
        when(groupMemberRepository.findAllByGroup_Id(10L))
                .thenReturn(List.of(
                        new GroupMember(group, user1, GroupRole.ADMIN),
                        new GroupMember(group, user2, GroupRole.MEMBER)
                ));
        when(currencyService.convertToBase(new BigDecimal("100.00"), null, null))
                .thenReturn(new CurrencyService.ConversionResult(
                        "INR", new BigDecimal("100.00"), BigDecimal.ONE, new BigDecimal("100.00")
                ));
        when(expenseRepository.save(any(Expense.class))).thenAnswer(inv -> {
            Expense e = inv.getArgument(0);
            ReflectionTestUtils.setField(e, "id", 50L);
            return e;
        });

        ExpenseRequest req = new ExpenseRequest(
                "Lunch",
                new BigDecimal("100.00"),
                1L,
                "Food",
                SplitType.EQUAL,
                List.of(
                        new ExpenseParticipantRequest(1L, null, null),
                        new ExpenseParticipantRequest(2L, null, null)
                ),
                null,
                null
        );

        ExpenseResponse res = expenseService.createExpense(10L, req, "u1@test.com");

        assertEquals(50L, res.id());
        assertEquals(new BigDecimal("100.00"), res.amount());
        assertEquals(2, res.splits().size());
        verify(notificationService).sendNotificationSafely(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void createExpense_nonMemberCreator_shouldThrowForbidden() {
        when(userRepository.findByEmail("out@test.com")).thenReturn(Optional.of(outsider));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 3L)).thenReturn(Optional.empty());

        ExpenseRequest req = new ExpenseRequest(
                "Lunch", new BigDecimal("100.00"), 1L, null, SplitType.EQUAL,
                List.of(new ExpenseParticipantRequest(1L, null, null)), null, null
        );

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> expenseService.createExpense(10L, req, "out@test.com"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }

    @Test
    void deleteExpense_nonCreatorNonAdminMember_shouldThrowForbidden() {
        Expense expense = new Expense("Dinner", new BigDecimal("200.00"), group, user1, user1, "Food", SplitType.EQUAL);
        ReflectionTestUtils.setField(expense, "id", 77L);

        when(userRepository.findByEmail("u2@test.com")).thenReturn(Optional.of(user2));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.findByGroup_IdAndUser_Id(10L, 2L))
                .thenReturn(Optional.of(new GroupMember(group, user2, GroupRole.MEMBER)));
        when(expenseRepository.findWithDetailsByIdAndGroupId(77L, 10L))
                .thenReturn(Optional.of(expense));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> expenseService.deleteExpense(10L, 77L, "u2@test.com"));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
    }
}
