package com.settleup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.MemberBalanceResponse;
import com.settleup.dto.SimplifiedDebtsResponse;
import com.settleup.dto.SuggestedPaymentResponse;
import com.settleup.entity.Group;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;

@Service
public class DebtSimplificationService {

    private final BalanceService balanceService;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public DebtSimplificationService(
            BalanceService balanceService,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository) {
        this.balanceService = balanceService;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    private static final class PartyBalance {
        private final Long userId;
        private final String userName;
        private BigDecimal remaining;

        private PartyBalance(Long userId, String userName, BigDecimal remaining) {
            this.userId = userId;
            this.userName = userName;
            this.remaining = remaining;
        }
    }

    @Transactional(readOnly = true)
    public SimplifiedDebtsResponse simplifyGroupDebts(Long groupId, String userEmail) {
        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));

        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this group");
        }

        List<MemberBalanceResponse> balances = balanceService.calculateGroupMemberBalances(groupId);
        List<SuggestedPaymentResponse> payments = computeGreedySimplifiedPayments(balances);

        return new SimplifiedDebtsResponse(group.getId(), group.getName(), payments);
    }

    /**
     * Greedy debt simplification: repeatedly matches the largest debtor with the
     * largest creditor. Reduces payment count without modifying persisted records.
     */
    public List<SuggestedPaymentResponse> computeGreedySimplifiedPayments(
            List<MemberBalanceResponse> balances) {

        Comparator<PartyBalance> maxHeapOrder = Comparator
                .<PartyBalance, BigDecimal>comparing(p -> p.remaining)
                .reversed()
                .thenComparingLong(p -> p.userId);

        PriorityQueue<PartyBalance> creditors = new PriorityQueue<>(maxHeapOrder);
        PriorityQueue<PartyBalance> debtors = new PriorityQueue<>(maxHeapOrder);

        for (MemberBalanceResponse b : balances) {
            int cmp = b.netBalance().compareTo(BigDecimal.ZERO);
            if (cmp > 0) {
                creditors.offer(new PartyBalance(
                        b.userId(), b.userName(), b.netBalance().setScale(2, RoundingMode.UNNECESSARY)));
            } else if (cmp < 0) {
                debtors.offer(new PartyBalance(
                        b.userId(), b.userName(), b.netBalance().abs().setScale(2, RoundingMode.UNNECESSARY)));
            }
        }

        List<SuggestedPaymentResponse> payments = new ArrayList<>();

        while (!creditors.isEmpty() && !debtors.isEmpty()) {
            PartyBalance creditor = creditors.poll();
            PartyBalance debtor = debtors.poll();

            BigDecimal payment = debtor.remaining.min(creditor.remaining);
            if (payment.compareTo(BigDecimal.ZERO) > 0) {
                payments.add(new SuggestedPaymentResponse(
                        debtor.userId,
                        debtor.userName,
                        creditor.userId,
                        creditor.userName,
                        payment.setScale(2, RoundingMode.UNNECESSARY)
                ));
            }

            BigDecimal debtorLeft = debtor.remaining.subtract(payment);
            BigDecimal creditorLeft = creditor.remaining.subtract(payment);

            if (debtorLeft.compareTo(BigDecimal.ZERO) > 0) {
                debtor.remaining = debtorLeft;
                debtors.offer(debtor);
            }
            if (creditorLeft.compareTo(BigDecimal.ZERO) > 0) {
                creditor.remaining = creditorLeft;
                creditors.offer(creditor);
            }
        }

        return payments;
    }
}
