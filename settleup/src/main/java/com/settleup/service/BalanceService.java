package com.settleup.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.BalanceStatus;
import com.settleup.dto.GroupBalancesResponse;
import com.settleup.dto.MemberBalanceResponse;
import com.settleup.dto.PersonalBalancesResponse;
import com.settleup.dto.PersonalGroupBalanceResponse;
import com.settleup.entity.Expense;
import com.settleup.entity.ExpenseSplit;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.Settlement;
import com.settleup.entity.SettlementStatus;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.ExpenseSplitRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.SettlementRepository;
import com.settleup.repository.UserRepository;

@Service
public class BalanceService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.UNNECESSARY);

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final ExpenseRepository expenseRepository;
    private final ExpenseSplitRepository expenseSplitRepository;
    private final SettlementRepository settlementRepository;

    public BalanceService(
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository,
            ExpenseRepository expenseRepository,
            ExpenseSplitRepository expenseSplitRepository,
            SettlementRepository settlementRepository) {
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
        this.expenseRepository = expenseRepository;
        this.expenseSplitRepository = expenseSplitRepository;
        this.settlementRepository = settlementRepository;
    }

    @Transactional(readOnly = true)
    public GroupBalancesResponse getGroupBalances(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Group group = getGroup(groupId);
        verifyMember(groupId, user.getId());

        List<Expense> expenses = expenseRepository.findAllByGroup_Id(groupId);
        BigDecimal totalGroupExpenses = expenses.stream()
                .map(Expense::getAmount)
                .reduce(ZERO, BigDecimal::add);

        List<MemberBalanceResponse> balances = calculateGroupMemberBalances(groupId, expenses);

        return new GroupBalancesResponse(
                group.getId(),
                group.getName(),
                totalGroupExpenses,
                balances
        );
    }

    @Transactional(readOnly = true)
    public PersonalBalancesResponse getMyBalances(String userEmail) {
        User user = getUserByEmail(userEmail);
        List<GroupMember> memberships = groupMemberRepository.findAllByUser_Id(user.getId());

        List<PersonalGroupBalanceResponse> groupBalances = new ArrayList<>();
        BigDecimal totalNet = ZERO;
        BigDecimal totalOwed = ZERO;
        BigDecimal totalReceivable = ZERO;

        for (GroupMember membership : memberships) {
            Group group = membership.getGroup();
            List<MemberBalanceResponse> balances = calculateGroupMemberBalances(group.getId());

            MemberBalanceResponse mine = balances.stream()
                    .filter(b -> b.userId().equals(user.getId()))
                    .findFirst()
                    .orElse(new MemberBalanceResponse(
                            user.getId(), user.getName(), user.getEmail(),
                            ZERO, ZERO, ZERO, ZERO, ZERO, BalanceStatus.SETTLED
                    ));

            totalNet = totalNet.add(mine.netBalance());
            if (mine.netBalance().compareTo(BigDecimal.ZERO) < 0) {
                totalOwed = totalOwed.add(mine.netBalance().abs());
            } else if (mine.netBalance().compareTo(BigDecimal.ZERO) > 0) {
                totalReceivable = totalReceivable.add(mine.netBalance());
            }

            groupBalances.add(new PersonalGroupBalanceResponse(
                    group.getId(),
                    group.getName(),
                    mine.totalPaid(),
                    mine.totalShare(),
                    mine.settlementsPaid(),
                    mine.settlementsReceived(),
                    mine.netBalance(),
                    mine.status()
            ));
        }

        return new PersonalBalancesResponse(
                user.getId(),
                totalNet,
                totalOwed,
                totalReceivable,
                groupBalances
        );
    }

    @Transactional(readOnly = true)
    public List<MemberBalanceResponse> calculateGroupMemberBalances(Long groupId) {
        List<Expense> expenses = expenseRepository.findAllByGroup_Id(groupId);
        return calculateGroupMemberBalances(groupId, expenses);
    }

    private List<MemberBalanceResponse> calculateGroupMemberBalances(Long groupId, List<Expense> expenses) {
        Map<Long, User> participants = new LinkedHashMap<>();
        for (GroupMember gm : groupMemberRepository.findAllByGroup_Id(groupId)) {
            participants.put(gm.getUser().getId(), gm.getUser());
        }

        Map<Long, BigDecimal> paidMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> shareMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> settlementsPaidMap = new LinkedHashMap<>();
        Map<Long, BigDecimal> settlementsReceivedMap = new LinkedHashMap<>();

        for (Expense expense : expenses) {
            User payer = expense.getPaidBy();
            participants.putIfAbsent(payer.getId(), payer);
            paidMap.merge(payer.getId(), expense.getAmount(), BigDecimal::add);
        }

        for (ExpenseSplit split : expenseSplitRepository.findAllByExpense_Group_Id(groupId)) {
            User u = split.getUser();
            participants.putIfAbsent(u.getId(), u);
            shareMap.merge(u.getId(), split.getShareAmount(), BigDecimal::add);
        }

        for (Settlement settlement : settlementRepository.findAllByGroup_IdAndStatus(
                groupId, SettlementStatus.COMPLETED)) {
            User paidBy = settlement.getPaidBy();
            User paidTo = settlement.getPaidTo();
            participants.putIfAbsent(paidBy.getId(), paidBy);
            participants.putIfAbsent(paidTo.getId(), paidTo);

            settlementsPaidMap.merge(paidBy.getId(), settlement.getAmount(), BigDecimal::add);
            settlementsReceivedMap.merge(paidTo.getId(), settlement.getAmount(), BigDecimal::add);
        }

        List<MemberBalanceResponse> result = new ArrayList<>(participants.size());
        for (User participant : participants.values()) {
            Long uid = participant.getId();
            BigDecimal totalPaid = paidMap.getOrDefault(uid, ZERO).setScale(2, RoundingMode.UNNECESSARY);
            BigDecimal totalShare = shareMap.getOrDefault(uid, ZERO).setScale(2, RoundingMode.UNNECESSARY);
            BigDecimal sPaid = settlementsPaidMap.getOrDefault(uid, ZERO).setScale(2, RoundingMode.UNNECESSARY);
            BigDecimal sReceived = settlementsReceivedMap.getOrDefault(uid, ZERO).setScale(2, RoundingMode.UNNECESSARY);

            // Net = (totalPaid - totalShare) + (settlementsPaid - settlementsReceived)
            BigDecimal net = totalPaid.subtract(totalShare).add(sPaid).subtract(sReceived)
                    .setScale(2, RoundingMode.UNNECESSARY);

            BalanceStatus status = determineStatus(net);

            result.add(new MemberBalanceResponse(
                    uid,
                    participant.getName(),
                    participant.getEmail(),
                    totalPaid,
                    totalShare,
                    sPaid,
                    sReceived,
                    net,
                    status
            ));
        }
        return result;
    }

    private BalanceStatus determineStatus(BigDecimal net) {
        int cmp = net.compareTo(BigDecimal.ZERO);
        if (cmp > 0) {
            return BalanceStatus.GETS_BACK;
        }
        if (cmp < 0) {
            return BalanceStatus.OWES;
        }
        return BalanceStatus.SETTLED;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "User not found"
                ));
    }

    private Group getGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Group not found"
                ));
    }

    private void verifyMember(Long groupId, Long userId) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not a member of this group"
            );
        }
    }
}
