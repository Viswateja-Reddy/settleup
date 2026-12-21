package com.settleup.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.MemberBalanceResponse;
import com.settleup.dto.PagedResponse;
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

@Service
public class SettlementService {

    private static final Logger log = LoggerFactory.getLogger(SettlementService.class);

    private final SettlementRepository settlementRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final BalanceService balanceService;
    private final ExpenseSplitCalculator splitCalculator;
    private final NotificationService notificationService;

    public SettlementService(
            SettlementRepository settlementRepository,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository,
            BalanceService balanceService,
            ExpenseSplitCalculator splitCalculator,
            NotificationService notificationService) {
        this.settlementRepository = settlementRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
        this.balanceService = balanceService;
        this.splitCalculator = splitCalculator;
        this.notificationService = notificationService;
    }

    @Transactional
    public SettlementResponse recordSettlement(
            Long groupId,
            SettlementRequest request,
            String headerIdempotencyKey,
            String payerEmail) {

        User payer = getUserByEmail(payerEmail);
        Group group = getGroup(groupId);
        verifyMember(groupId, payer.getId(), HttpStatus.FORBIDDEN, "You are not a member of this group");

        if (payer.getId().equals(request.paidToUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot record a settlement to yourself");
        }

        User recipient = userRepository.findById(request.paidToUserId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Recipient user not found"));
        verifyMember(groupId, recipient.getId(), HttpStatus.BAD_REQUEST, "Recipient is not a member of this group");

        BigDecimal amount = splitCalculator.normalizeMonetaryAmount(request.amount(), "Settlement amount");

        String effectiveIdempotencyKey = resolveIdempotencyKey(headerIdempotencyKey, request.idempotencyKey());
        if (effectiveIdempotencyKey != null) {
            boolean duplicate = settlementRepository
                    .findByGroup_IdAndPaidBy_IdAndIdempotencyKey(groupId, payer.getId(), effectiveIdempotencyKey)
                    .isPresent();
            if (duplicate) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Duplicate settlement request detected"
                );
            }
        }

        List<MemberBalanceResponse> balances = balanceService.calculateGroupMemberBalances(groupId);

        BigDecimal payerNet = findNetBalance(balances, payer.getId());
        BigDecimal recipientNet = findNetBalance(balances, recipient.getId());

        if (payerNet.compareTo(BigDecimal.ZERO) >= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You do not owe any money in this group"
            );
        }
        if (recipientNet.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Recipient is not owed any money in this group"
            );
        }

        BigDecimal maxSettleable = payerNet.abs().min(recipientNet);
        if (amount.compareTo(maxSettleable) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Settlement amount (" + amount + ") exceeds the maximum settleable amount (" + maxSettleable + ")"
            );
        }

        String note = request.note() != null && !request.note().isBlank() ? request.note().trim() : null;

        Settlement settlement = new Settlement(
                group,
                payer,
                recipient,
                payer,
                amount,
                SettlementStatus.COMPLETED,
                note,
                effectiveIdempotencyKey
        );

        Settlement saved = settlementRepository.save(settlement);
        log.info("Recorded settlement id={} in groupId={} from userId={} to userId={} amount={}",
                saved.getId(), groupId, payer.getId(), recipient.getId(), amount);

        notificationService.sendNotificationSafely(
                recipient.getEmail(),
                "Settlement received in " + group.getName(),
                payer.getName() + " recorded a settlement of " + amount + " INR to you.",
                "SETTLEMENT_RECORDED"
        );

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> getGroupSettlements(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId(), HttpStatus.FORBIDDEN, "You are not a member of this group");

        return settlementRepository.findAllWithDetailsByGroupId(groupId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<SettlementResponse> getGroupSettlementsPaged(
            Long groupId,
            String userEmail,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId(), HttpStatus.FORBIDDEN, "You are not a member of this group");

        Pageable pageable = PaginationUtils.buildPageable(
                page, size, sortBy, sortDir,
                Set.of("id", "createdAt", "amount"),
                "createdAt"
        );

        Page<SettlementResponse> result = settlementRepository
                .findAllByGroup_Id(groupId, pageable)
                .map(this::mapToResponse);

        return PagedResponse.from(result);
    }

    private BigDecimal findNetBalance(List<MemberBalanceResponse> balances, Long userId) {
        return balances.stream()
                .filter(b -> b.userId().equals(userId))
                .map(MemberBalanceResponse::netBalance)
                .findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private String resolveIdempotencyKey(String headerKey, String bodyKey) {
        if (headerKey != null && !headerKey.isBlank()) {
            return headerKey.trim();
        }
        if (bodyKey != null && !bodyKey.isBlank()) {
            return bodyKey.trim();
        }
        return null;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Group getGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private void verifyMember(Long groupId, Long userId, HttpStatus status, String message) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(status, message);
        }
    }

    private SettlementResponse mapToResponse(Settlement s) {
        return new SettlementResponse(
                s.getId(),
                s.getGroup().getId(),
                s.getPaidBy().getId(),
                s.getPaidBy().getName(),
                s.getPaidTo().getId(),
                s.getPaidTo().getName(),
                s.getAmount(),
                s.getStatus(),
                s.getNote(),
                s.getCreatedAt()
        );
    }
}
