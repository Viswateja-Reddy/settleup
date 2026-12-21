package com.settleup.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.dto.ExpenseParticipantRequest;
import com.settleup.dto.ExpenseRequest;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.RecurrenceFrequency;
import com.settleup.entity.RecurringExpense;
import com.settleup.entity.RecurringExpenseParticipant;
import com.settleup.entity.SplitType;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.RecurringExpenseRepository;
import com.settleup.repository.UserRepository;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Service
public class RecurringExpenseService {

    private static final Logger log = LoggerFactory.getLogger(RecurringExpenseService.class);

    public record RecurringExpenseRequest(
            @NotBlank @Size(max = 255) String description,
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotNull Long paidByUserId,
            @Size(max = 50) String category,
            @NotNull SplitType splitType,
            @NotEmpty @Valid List<ExpenseParticipantRequest> participants,
            @NotNull RecurrenceFrequency frequency,
            @NotNull LocalDate startDate,
            LocalDate endDate
    ) {
    }

    public record RecurringExpenseResponse(
            Long id,
            Long groupId,
            String description,
            BigDecimal amount,
            Long paidByUserId,
            String category,
            SplitType splitType,
            RecurrenceFrequency frequency,
            LocalDate startDate,
            LocalDate endDate,
            LocalDate nextExecutionDate,
            LocalDate lastExecutedDate,
            boolean active,
            Instant createdAt
    ) {
    }

    private final RecurringExpenseRepository recurringRepo;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final ExpenseSplitCalculator splitCalculator;
    private final ExpenseService expenseService;

    public RecurringExpenseService(
            RecurringExpenseRepository recurringRepo,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository,
            ExpenseSplitCalculator splitCalculator,
            ExpenseService expenseService) {
        this.recurringRepo = recurringRepo;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
        this.splitCalculator = splitCalculator;
        this.expenseService = expenseService;
    }

    @Transactional
    public RecurringExpenseResponse createRecurringExpense(
            Long groupId,
            RecurringExpenseRequest request,
            String creatorEmail) {

        User creator = getUserByEmail(creatorEmail);
        Group group = getGroup(groupId);
        verifyMember(groupId, creator.getId());

        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "endDate cannot be before startDate");
        }

        Map<Long, User> memberUsers = groupMemberRepository.findAllByGroup_Id(groupId).stream()
                .map(GroupMember::getUser)
                .collect(Collectors.toMap(User::getId, Function.identity()));

        User paidBy = memberUsers.get(request.paidByUserId());
        if (paidBy == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payer is not a member of this group");
        }

        // Validate splits upfront
        splitCalculator.calculate(request.amount(), request.splitType(), request.participants());
        BigDecimal normalizedAmount = splitCalculator.normalizeMonetaryAmount(request.amount(), "Amount");

        RecurringExpense entity = new RecurringExpense(
                group,
                paidBy,
                creator,
                request.description().trim(),
                normalizedAmount,
                request.category() != null && !request.category().isBlank() ? request.category().trim() : null,
                request.splitType(),
                request.frequency(),
                request.startDate(),
                request.endDate()
        );

        for (ExpenseParticipantRequest p : request.participants()) {
            User participant = memberUsers.get(p.userId());
            if (participant == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Participant " + p.userId() + " is not a member of this group"
                );
            }
            entity.getParticipants().add(new RecurringExpenseParticipant(
                    entity, participant, p.shareAmount(), p.percentage()
            ));
        }

        RecurringExpense saved = recurringRepo.save(entity);
        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<RecurringExpenseResponse> getRecurringExpenses(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId());

        return recurringRepo.findAllByGroup_IdOrderByCreatedAtDesc(groupId)
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Transactional
    public RecurringExpenseResponse deactivateRecurringExpense(Long groupId, Long recurringId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId());

        RecurringExpense entity = recurringRepo.findByIdAndGroup_Id(recurringId, groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recurring expense not found"));
        entity.setActive(false);
        return mapToResponse(recurringRepo.save(entity));
    }

    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void scheduledProcessDue() {
        processDueRecurringExpenses(LocalDate.now());
    }

    @Transactional
    public int processDueRecurringExpenses(LocalDate asOfDate) {
        List<RecurringExpense> dueList = recurringRepo
                .findAllByActiveTrueAndNextExecutionDateLessThanEqual(asOfDate);

        int generatedCount = 0;
        for (RecurringExpense rec : dueList) {
            // Idempotency guard: skip if already executed for current nextExecutionDate
            if (rec.getLastExecutedDate() != null
                    && !rec.getLastExecutedDate().isBefore(rec.getNextExecutionDate())) {
                continue;
            }
            if (rec.getEndDate() != null && rec.getNextExecutionDate().isAfter(rec.getEndDate())) {
                rec.setActive(false);
                recurringRepo.save(rec);
                continue;
            }

            List<ExpenseParticipantRequest> participantReqs = rec.getParticipants().stream()
                    .map(p -> new ExpenseParticipantRequest(
                            p.getUser().getId(), p.getShareAmount(), p.getPercentage()
                    ))
                    .toList();

            ExpenseRequest expenseRequest = new ExpenseRequest(
                    rec.getDescription(),
                    rec.getAmount(),
                    rec.getPaidBy().getId(),
                    rec.getCategory(),
                    rec.getSplitType(),
                    participantReqs,
                    null,
                    null
            );

            expenseService.createExpense(
                    rec.getGroup().getId(),
                    expenseRequest,
                    rec.getCreatedBy().getEmail()
            );

            LocalDate executedDate = rec.getNextExecutionDate();
            rec.setLastExecutedDate(executedDate);
            LocalDate nextDate = advanceDate(executedDate, rec.getFrequency());
            rec.setNextExecutionDate(nextDate);

            if (rec.getEndDate() != null && nextDate.isAfter(rec.getEndDate())) {
                rec.setActive(false);
            }

            recurringRepo.save(rec);
            generatedCount++;
            log.info("Generated recurring expense for template id={} on {}", rec.getId(), executedDate);
        }
        return generatedCount;
    }

    private LocalDate advanceDate(LocalDate current, RecurrenceFrequency frequency) {
        return switch (frequency) {
            case DAILY -> current.plusDays(1);
            case WEEKLY -> current.plusWeeks(1);
            case MONTHLY -> current.plusMonths(1);
            case YEARLY -> current.plusYears(1);
        };
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Group getGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private void verifyMember(Long groupId, Long userId) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this group");
        }
    }

    private RecurringExpenseResponse mapToResponse(RecurringExpense r) {
        return new RecurringExpenseResponse(
                r.getId(),
                r.getGroup().getId(),
                r.getDescription(),
                r.getAmount(),
                r.getPaidBy().getId(),
                r.getCategory(),
                r.getSplitType(),
                r.getFrequency(),
                r.getStartDate(),
                r.getEndDate(),
                r.getNextExecutionDate(),
                r.getLastExecutedDate(),
                r.isActive(),
                r.getCreatedAt()
        );
    }
}
