package com.settleup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.NotificationLogRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.JwtService;
import com.settleup.service.RecurringExpenseService;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase10V2FeaturesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private NotificationLogRepository notificationLogRepository;
    @Autowired private RecurringExpenseService recurringExpenseService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User user1;
    private User user2;
    private Group group;
    private String token1;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Password@123");

        user1 = userRepository.save(new User("V2 User 1", "v2a." + suffix + "@test.com", encoded));
        user2 = userRepository.save(new User("V2 User 2", "v2b." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("V2 Group " + suffix, "Phase 10", user1));
        groupMemberRepository.save(new GroupMember(group, user1, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, user2, GroupRole.MEMBER));

        token1 = jwtService.generateToken(user1.getEmail());
    }

    @Test
    void categoriesMultiCurrencyAnalyticsReportsReceiptsAndRecurring_shouldWorkEndToEnd() throws Exception {
        // 1. Categories
        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].code").value("FOOD"));

        // 2. Multi-currency rate USD -> INR = 85.00
        mockMvc.perform(put("/api/currencies/rates")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fromCurrency":"USD","toCurrency":"INR","rate":85.00}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rate").value(85.00));

        // Create USD 10.00 expense -> converts to INR 850.00
        String usdExpense = """
                {
                  "description": "Cloud Hosting",
                  "amount": 10.00,
                  "currency": "USD",
                  "paidByUserId": %d,
                  "category": "UTILITIES",
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(user1.getId(), user1.getId(), user2.getId());

        MvcResult expRes = mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(usdExpense))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amount").value(850.00))
                .andExpect(jsonPath("$.data.currency").value("USD"))
                .andExpect(jsonPath("$.data.originalAmount").value(10.00))
                .andReturn();

        long expenseId = objectMapper.readTree(expRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // Notification log recorded for user2
        assertEquals(1, notificationLogRepository.findAllByRecipientEmailOrderByCreatedAtDesc(user2.getEmail()).size());

        // 3. Receipt upload (valid PNG magic bytes) + download
        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile validPng = new MockMultipartFile(
                "file", "receipt.png", "image/png", pngHeader
        );
        mockMvc.perform(multipart("/api/groups/{groupId}/expenses/{expenseId}/receipt", group.getId(), expenseId)
                        .file(validPng)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.originalFileName").value("receipt.png"));

        mockMvc.perform(get("/api/groups/{groupId}/expenses/{expenseId}/receipt", group.getId(), expenseId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        // Invalid magic bytes rejected
        MockMultipartFile fakePng = new MockMultipartFile(
                "file", "evil.png", "image/png", "not-a-png".getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/groups/{groupId}/expenses/{expenseId}/receipt", group.getId(), expenseId)
                        .file(fakePng)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isBadRequest());

        // 4. Analytics
        mockMvc.perform(get("/api/groups/{groupId}/analytics", group.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalGroupSpending").value(850.00))
                .andExpect(jsonPath("$.data.highestSpendingCategory.category").value("UTILITIES"));

        // 5. CSV & PDF Reports
        MvcResult csvRes = mockMvc.perform(get("/api/groups/{groupId}/reports/expenses.csv", group.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(csvRes.getResponse().getContentAsString().contains("Cloud Hosting"));

        MvcResult pdfRes = mockMvc.perform(get("/api/groups/{groupId}/reports/expenses.pdf", group.getId())
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 100);
        assertEquals('%', (char) pdfBytes[0]);
        assertEquals('P', (char) pdfBytes[1]);
        assertEquals('D', (char) pdfBytes[2]);
        assertEquals('F', (char) pdfBytes[3]);

        // 6. Recurring expenses + idempotent execution
        LocalDate today = LocalDate.now();
        String recBody = """
                {
                  "description": "Monthly Rent",
                  "amount": 10000.00,
                  "paidByUserId": %d,
                  "category": "ACCOMMODATION",
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}],
                  "frequency": "MONTHLY",
                  "startDate": "%s"
                }
                """.formatted(user1.getId(), user1.getId(), user2.getId(), today);

        MvcResult recRes = mockMvc.perform(post("/api/groups/{groupId}/recurring-expenses", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recBody))
                .andExpect(status().isCreated())
                .andReturn();

        long recId = objectMapper.readTree(recRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        int firstRun = recurringExpenseService.processDueRecurringExpenses(today);
        int secondRun = recurringExpenseService.processDueRecurringExpenses(today);
        assertEquals(1, firstRun);
        assertEquals(0, secondRun);
        assertEquals(2, expenseRepository.findAllByGroup_Id(group.getId()).size());

        mockMvc.perform(patch("/api/groups/{groupId}/recurring-expenses/{id}/deactivate", group.getId(), recId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));
    }
}
