package com.settleup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.settleup.entity.Expense;
import com.settleup.entity.ExpenseSplit;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.ExpenseSplitRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.JwtService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase5ExpenseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private GroupMemberRepository groupMemberRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseSplitRepository expenseSplitRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    private User user1;
    private User user2;
    private User user3;
    private User outsider;
    private Group group;
    private String user1Token;
    private String user2Token;
    private String outsiderToken;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Password@123");

        user1 = userRepository.save(new User("User One", "u1." + suffix + "@test.com", encoded));
        user2 = userRepository.save(new User("User Two", "u2." + suffix + "@test.com", encoded));
        user3 = userRepository.save(new User("User Three", "u3." + suffix + "@test.com", encoded));
        outsider = userRepository.save(new User("Outsider", "out." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("Trip " + suffix, "Phase 5 test group", user1));
        groupMemberRepository.save(new GroupMember(group, user1, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, user2, GroupRole.MEMBER));
        groupMemberRepository.save(new GroupMember(group, user3, GroupRole.MEMBER));

        user1Token = jwtService.generateToken(user1.getEmail());
        user2Token = jwtService.generateToken(user2.getEmail());
        outsiderToken = jwtService.generateToken(outsider.getEmail());
    }

    @Test
    void createEditDeleteAndHistory_shouldPersistAndUpdateSplitsInDatabase() throws Exception {
        String createBody = """
                {
                  "description": "Dinner",
                  "amount": 1000.00,
                  "paidByUserId": %d,
                  "category": "Food",
                  "splitType": "EQUAL",
                  "participants": [
                    {"userId": %d},
                    {"userId": %d},
                    {"userId": %d}
                  ]
                }
                """.formatted(user1.getId(), user1.getId(), user2.getId(), user3.getId());

        MvcResult createResult = mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.amount").value(1000.00))
                .andExpect(jsonPath("$.data.splits.length()").value(3))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long expenseId = createdJson.get("data").get("id").asLong();

        // Verify database splits sum to 1000.00
        List<ExpenseSplit> dbSplits = expenseSplitRepository.findAllByExpense_Id(expenseId);
        assertEquals(3, dbSplits.size());
        BigDecimal dbSum = dbSplits.stream()
                .map(ExpenseSplit::getShareAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, new BigDecimal("1000.00").compareTo(dbSum));

        // Fetch group expense history and single expense
        mockMvc.perform(get("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].description").value("Dinner"));

        mockMvc.perform(get("/api/groups/{groupId}/expenses/{expenseId}", group.getId(), expenseId)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(expenseId));

        // Edit expense to EXACT split with 2 participants
        String updateBody = """
                {
                  "description": "Updated Dinner",
                  "amount": 800.00,
                  "paidByUserId": %d,
                  "category": "Food",
                  "splitType": "EXACT",
                  "participants": [
                    {"userId": %d, "shareAmount": 500.00},
                    {"userId": %d, "shareAmount": 300.00}
                  ]
                }
                """.formatted(user2.getId(), user1.getId(), user2.getId());

        mockMvc.perform(put("/api/groups/{groupId}/expenses/{expenseId}", group.getId(), expenseId)
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.description").value("Updated Dinner"))
                .andExpect(jsonPath("$.data.splits.length()").value(2));

        List<ExpenseSplit> updatedSplits = expenseSplitRepository.findAllByExpense_Id(expenseId);
        assertEquals(2, updatedSplits.size());
        Expense updatedExpense = expenseRepository.findById(expenseId).orElseThrow();
        assertEquals(0, new BigDecimal("800.00").compareTo(updatedExpense.getAmount()));

        // Delete expense
        mockMvc.perform(delete("/api/groups/{groupId}/expenses/{expenseId}", group.getId(), expenseId)
                        .header("Authorization", "Bearer " + user1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertFalse(expenseRepository.existsById(expenseId));
        assertTrue(expenseSplitRepository.findAllByExpense_Id(expenseId).isEmpty());
    }

    @Test
    void validationAndAuthorization_shouldReturnExpectedHttpStatuses() throws Exception {
        // Unauthenticated -> 401
        mockMvc.perform(get("/api/groups/{groupId}/expenses", group.getId()))
                .andExpect(status().isUnauthorized());

        // Outsider -> 403
        String validBody = """
                {
                  "description": "Lunch",
                  "amount": 300.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}]
                }
                """.formatted(user1.getId(), user1.getId());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + outsiderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden());

        // Non-member payer -> 400
        String nonMemberPayerBody = """
                {
                  "description": "Lunch",
                  "amount": 300.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}]
                }
                """.formatted(outsider.getId(), user1.getId());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonMemberPayerBody))
                .andExpect(status().isBadRequest());

        // Non-member participant -> 400
        String nonMemberParticipantBody = """
                {
                  "description": "Lunch",
                  "amount": 300.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(user1.getId(), user1.getId(), outsider.getId());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + user1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonMemberParticipantBody))
                .andExpect(status().isBadRequest());
    }
}
