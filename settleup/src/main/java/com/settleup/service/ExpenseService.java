package com.settleup.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.ExpenseRequest;
import com.settleup.dto.ExpenseResponse;
import com.settleup.dto.ExpenseSplitResponse;
import com.settleup.dto.PagedResponse;
import com.settleup.entity.Expense;
import com.settleup.entity.ExpenseSplit;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.SplitType;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.ExpenseSpecification;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.ReceiptMetadataRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.ExpenseSplitCalculator.CalculatedSplit;

import jakarta.persistence.EntityManager;

@Service
public class ExpenseService {

    private static final Logger log = LoggerFactory.getLogger(ExpenseService.class);

    private final ExpenseRepository expenseRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final ExpenseSplitCalculator splitCalculator;
    private final CurrencyService currencyService;
    private final ReceiptMetadataRepository receiptMetadataRepository;
    private final NotificationService notificationService;
    private final EntityManager entityManager;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository,
            ExpenseSplitCalculator splitCalculator,
            CurrencyService currencyService,
            ReceiptMetadataRepository receiptMetadataRepository,
            NotificationService notificationService,
            EntityManager entityManager) {
        this.expenseRepository = expenseRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
        this.splitCalculator = splitCalculator;
        this.currencyService = currencyService;
        this.receiptMetadataRepository = receiptMetadataRepository;
        this.notificationService = notificationService;
        this.entityManager = entityManager;
    }

    @Transactional
    public ExpenseResponse createExpense(
            Long groupId,
            ExpenseRequest request,
            String creatorEmail) {

        User creator = getUserByEmail(creatorEmail);
        Group group = getGroup(groupId);
        verifyGroupMember(groupId, creator.getId());

        Map<Long, User> memberUsers = loadGroupMembersMap(groupId);
        User paidBy = requireGroupMember(memberUsers, request.paidByUserId(), "Payer");

        CurrencyService.ConversionResult conversion = currencyService.convertToBase(
                request.amount(), request.currency(), request.exchangeRate()
        );
        BigDecimal normalizedAmount = conversion.convertedAmountInBase();

        List<CalculatedSplit> calculatedSplits = splitCalculator.calculate(
                normalizedAmount,
                request.splitType(),
                request.participants()
        );

        String category = normalizeCategory(request.category());

        Expense expense = new Expense(
                request.description().trim(),
                normalizedAmount,
                group,
                paidBy,
                creator,
                category,
                request.splitType()
        );
        expense.setCurrency(conversion.currency());
        expense.setOriginalAmount(conversion.originalAmount());
        expense.setExchangeRate(conversion.exchangeRate());

        List<ExpenseSplit> splitEntities = buildSplitEntities(expense, calculatedSplits, memberUsers);
        expense.replaceSplits(splitEntities);

        Expense saved = expenseRepository.save(expense);
        log.info("Created expense id={} in group id={} amount={} splitType={} by userId={}",
                saved.getId(), groupId, normalizedAmount, request.splitType(), creator.getId());

        for (User member : memberUsers.values()) {
            if (!member.getId().equals(creator.getId())) {
                notificationService.sendNotificationSafely(
                        member.getEmail(),
                        "New expense in " + group.getName() + ": " + saved.getDescription(),
                        creator.getName() + " added an expense of " + saved.getAmount() + " INR.",
                        "EXPENSE_CREATED"
                );
            }
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ExpenseResponse> getGroupExpenses(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyGroupMember(groupId, user.getId());

        return expenseRepository.findAllWithDetailsByGroupId(groupId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<ExpenseResponse> searchGroupExpenses(
            Long groupId,
            String userEmail,
            String description,
            Long paidByUserId,
            SplitType splitType,
            String category,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            Instant startDate,
            Instant endDate,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyGroupMember(groupId, user.getId());

        Pageable pageable = PaginationUtils.buildPageable(
                page, size, sortBy, sortDir,
                Set.of("id", "createdAt", "updatedAt", "amount", "description"),
                "createdAt"
        );

        Page<ExpenseResponse> result = expenseRepository
                .findAll(ExpenseSpecification.filter(
                        groupId, description, paidByUserId, splitType, category,
                        minAmount, maxAmount, startDate, endDate
                ), pageable)
                .map(this::mapToResponse);

        return PagedResponse.from(result);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse getExpenseById(Long groupId, Long expenseId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyGroupMember(groupId, user.getId());

        Expense expense = expenseRepository.findWithDetailsByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Expense not found"
                ));

        return mapToResponse(expense);
    }

    @Transactional
    public ExpenseResponse updateExpense(
            Long groupId,
            Long expenseId,
            ExpenseRequest request,
            String userEmail) {

        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        GroupMember membership = verifyGroupMember(groupId, user.getId());

        Expense expense = expenseRepository.findWithDetailsByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Expense not found"
                ));

        verifyModifyPermission(expense, user, membership);

        Map<Long, User> memberUsers = loadGroupMembersMap(groupId);
        User paidBy = requireGroupMember(memberUsers, request.paidByUserId(), "Payer");

        CurrencyService.ConversionResult conversion = currencyService.convertToBase(
                request.amount(), request.currency(), request.exchangeRate()
        );
        BigDecimal normalizedAmount = conversion.convertedAmountInBase();

        List<CalculatedSplit> calculatedSplits = splitCalculator.calculate(
                normalizedAmount,
                request.splitType(),
                request.participants()
        );

        expense.setDescription(request.description().trim());
        expense.setAmount(normalizedAmount);
        expense.setCurrency(conversion.currency());
        expense.setOriginalAmount(conversion.originalAmount());
        expense.setExchangeRate(conversion.exchangeRate());
        expense.setPaidBy(paidBy);
        expense.setCategory(normalizeCategory(request.category()));
        expense.setSplitType(request.splitType());

        // Flush orphan removals before inserting new splits to satisfy uk_expense_split_user
        expense.getSplits().clear();
        entityManager.flush();

        List<ExpenseSplit> newSplits = buildSplitEntities(expense, calculatedSplits, memberUsers);
        expense.replaceSplits(newSplits);

        Expense saved = expenseRepository.save(expense);
        log.info("Updated expense id={} in group id={} amount={} splitType={} by userId={}",
                saved.getId(), groupId, normalizedAmount, request.splitType(), user.getId());

        return mapToResponse(saved);
    }

    @Transactional
    public void deleteExpense(Long groupId, Long expenseId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        GroupMember membership = verifyGroupMember(groupId, user.getId());

        Expense expense = expenseRepository.findWithDetailsByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Expense not found"
                ));

        verifyModifyPermission(expense, user, membership);

        receiptMetadataRepository.findByExpense_Id(expenseId).ifPresent(receipt -> {
            receiptMetadataRepository.delete(receipt);
            receiptMetadataRepository.flush();
        });

        expenseRepository.delete(expense);
        log.info("Deleted expense id={} in group id={} by userId={}", expenseId, groupId, user.getId());
    }

    private List<ExpenseSplit> buildSplitEntities(
            Expense expense,
            List<CalculatedSplit> calculatedSplits,
            Map<Long, User> memberUsers) {

        List<ExpenseSplit> splitEntities = new ArrayList<>(calculatedSplits.size());
        for (CalculatedSplit calc : calculatedSplits) {
            User participant = requireGroupMember(memberUsers, calc.userId(), "Participant");
            splitEntities.add(new ExpenseSplit(expense, participant, calc.shareAmount(), calc.percentage()));
        }
        return splitEntities;
    }

    private Map<Long, User> loadGroupMembersMap(Long groupId) {
        return groupMemberRepository.findAllByGroup_Id(groupId)
                .stream()
                .map(GroupMember::getUser)
                .collect(Collectors.toMap(User::getId, Function.identity()));
    }

    private User requireGroupMember(Map<Long, User> memberUsers, Long userId, String roleLabel) {
        User user = memberUsers.get(userId);
        if (user == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    roleLabel + " (userId: " + userId + ") is not a member of this group"
            );
        }
        return user;
    }

    private void verifyModifyPermission(Expense expense, User user, GroupMember membership) {
        boolean isCreator = expense.getCreatedBy().getId().equals(user.getId());
        boolean isPayer = expense.getPaidBy().getId().equals(user.getId());
        boolean isAdmin = membership.getRole() == GroupRole.ADMIN;

        if (!isCreator && !isPayer && !isAdmin) {
            log.warn("Unauthorized expense modification attempt: expenseId={} by userId={}",
                    expense.getId(), user.getId());
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the expense creator, payer, or a group admin can modify this expense"
            );
        }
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

    private GroupMember verifyGroupMember(Long groupId, Long userId) {
        return groupMemberRepository.findByGroup_IdAndUser_Id(groupId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You are not a member of this group"
                ));
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.trim();
    }

    private ExpenseResponse mapToResponse(Expense expense) {
        List<ExpenseSplitResponse> splitResponses = expense.getSplits()
                .stream()
                .map(s -> new ExpenseSplitResponse(
                        s.getUser().getId(),
                        s.getUser().getName(),
                        s.getUser().getEmail(),
                        s.getShareAmount(),
                        s.getPercentage()
                ))
                .toList();

        return new ExpenseResponse(
                expense.getId(),
                expense.getGroup().getId(),
                expense.getDescription(),
                expense.getAmount(),
                expense.getPaidBy().getId(),
                expense.getPaidBy().getName(),
                expense.getCreatedBy().getId(),
                expense.getCreatedBy().getName(),
                expense.getCategory(),
                expense.getSplitType(),
                expense.getCurrency(),
                expense.getOriginalAmount(),
                expense.getExchangeRate(),
                splitResponses,
                expense.getCreatedAt(),
                expense.getUpdatedAt()
        );
    }
}
