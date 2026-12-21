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

import com.settleup.dto.BalanceStatus;
import com.settleup.dto.MemberBalanceResponse;
import com.settleup.dto.SettlementRequest;
import com.settleup.dto.SettlementResponse;
import com.settleup.entity.Group;
import com.settleup.entity.Settlement;
import com.settleup.entity.SettlementStatus;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.SettlementRepository;
import com.settleup.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class SettlementServiceTest {

    @Mock
    private SettlementRepository settlementRepository;
    @Mock
    private GroupRepository groupRepository;
    @Mock
    private GroupMemberRepository groupMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BalanceService balanceService;
    @Mock
    private NotificationService notificationService;

    private ExpenseSplitCalculator splitCalculator;
    private SettlementService settlementService;

    private User payer;
    private User recipient;
    private Group group;

    @BeforeEach
    void setUp() {
        splitCalculator = new ExpenseSplitCalculator();
        settlementService = new SettlementService(
                settlementRepository,
                groupRepository,
                groupMemberRepository,
                userRepository,
                balanceService,
                splitCalculator,
                notificationService
        );
        payer = new User("Debtor", "debtor@test.com", "hash");
        payer.setId(2L);
        recipient = new User("Creditor", "creditor@test.com", "hash");
        recipient.setId(1L);
        group = new Group("Trip", "Trip", recipient);
        ReflectionTestUtils.setField(group, "id", 10L);
    }

    @Test
    void recordSettlement_validPartial_shouldSaveAndNotify() {
        when(userRepository.findByEmail("debtor@test.com")).thenReturn(Optional.of(payer));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(recipient));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 1L)).thenReturn(true);
        when(settlementRepository.findByGroup_IdAndPaidBy_IdAndIdempotencyKey(10L, 2L, "key-1"))
                .thenReturn(Optional.empty());
        when(balanceService.calculateGroupMemberBalances(10L)).thenReturn(List.of(
                new MemberBalanceResponse(1L, "Creditor", "creditor@test.com",
                        new BigDecimal("500.00"), new BigDecimal("250.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                        new BigDecimal("250.00"), BalanceStatus.GETS_BACK),
                new MemberBalanceResponse(2L, "Debtor", "debtor@test.com",
                        BigDecimal.ZERO, new BigDecimal("250.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                        new BigDecimal("-250.00"), BalanceStatus.OWES)
        ));
        when(settlementRepository.save(any(Settlement.class))).thenAnswer(inv -> {
            Settlement s = inv.getArgument(0);
            ReflectionTestUtils.setField(s, "id", 99L);
            return s;
        });

        SettlementRequest req = new SettlementRequest(1L, new BigDecimal("100.00"), "Partial", null);
        SettlementResponse res = settlementService.recordSettlement(10L, req, "key-1", "debtor@test.com");

        assertEquals(99L, res.id());
        assertEquals(new BigDecimal("100.00"), res.amount());
        assertEquals(SettlementStatus.COMPLETED, res.status());
        verify(notificationService).sendNotificationSafely(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void recordSettlement_selfPayment_shouldThrowBadRequest() {
        when(userRepository.findByEmail("debtor@test.com")).thenReturn(Optional.of(payer));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(true);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> settlementService.recordSettlement(10L,
                        new SettlementRequest(2L, new BigDecimal("50.00"), null, null), null, "debtor@test.com"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void recordSettlement_exceedsDebt_shouldThrowBadRequest() {
        when(userRepository.findByEmail("debtor@test.com")).thenReturn(Optional.of(payer));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(recipient));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 1L)).thenReturn(true);
        when(balanceService.calculateGroupMemberBalances(10L)).thenReturn(List.of(
                new MemberBalanceResponse(1L, "Creditor", "creditor@test.com",
                        new BigDecimal("100.00"), new BigDecimal("50.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                        new BigDecimal("50.00"), BalanceStatus.GETS_BACK),
                new MemberBalanceResponse(2L, "Debtor", "debtor@test.com",
                        BigDecimal.ZERO, new BigDecimal("50.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                        new BigDecimal("-50.00"), BalanceStatus.OWES)
        ));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> settlementService.recordSettlement(10L,
                        new SettlementRequest(1L, new BigDecimal("60.00"), null, null), null, "debtor@test.com"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void recordSettlement_duplicateIdempotencyKey_shouldThrowConflict() {
        when(userRepository.findByEmail("debtor@test.com")).thenReturn(Optional.of(payer));
        when(groupRepository.findById(10L)).thenReturn(Optional.of(group));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 2L)).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(recipient));
        when(groupMemberRepository.existsByGroup_IdAndUser_Id(10L, 1L)).thenReturn(true);
        when(settlementRepository.findByGroup_IdAndPaidBy_IdAndIdempotencyKey(10L, 2L, "dup-key"))
                .thenReturn(Optional.of(new Settlement()));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> settlementService.recordSettlement(10L,
                        new SettlementRequest(1L, new BigDecimal("20.00"), null, "dup-key"), null, "debtor@test.com"));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }
}
