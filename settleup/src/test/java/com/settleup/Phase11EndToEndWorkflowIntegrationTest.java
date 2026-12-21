package com.settleup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.ExpenseSplitRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase11EndToEndWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseSplitRepository expenseSplitRepository;

    @Test
    void workflow1_registerLoginGroupExpenseBalanceSimplifyAndSettle() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String emailA = "wf1a." + suffix + "@test.com";
        String emailB = "wf1b." + suffix + "@test.com";
        String emailC = "wf1c." + suffix + "@test.com";
        String pw = "Pass1234!";

        long idA = registerUser("Alice", emailA, pw);
        long idB = registerUser("Bob", emailB, pw);
        long idC = registerUser("Charlie", emailC, pw);

        String tokenA = loginUser(emailA, pw);
        String tokenB = loginUser(emailB, pw);

        long groupId = createGroup(tokenA, "WF1 Trip");
        addMember(tokenA, groupId, emailB);
        addMember(tokenA, groupId, emailC);

        // Alice pays 900 equally for Alice, Bob, Charlie -> A: +600, B: -300, C: -300
        String expBody = """
                {
                  "description": "Hotel",
                  "amount": 900.00,
                  "paidByUserId": %d,
                  "category": "Accommodation",
                  "splitType": "EQUAL",
                  "participants": [
                    {"userId": %d},
                    {"userId": %d},
                    {"userId": %d}
                  ]
                }
                """.formatted(idA, idA, idB, idC);

        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amount").value(900.00));

        // Check simplified debts
        mockMvc.perform(get("/api/groups/" + groupId + "/simplified-debts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedPayments.length()").value(2));

        // Bob settles 300 to Alice
        String settleBody = """
                {
                  "paidToUserId": %d,
                  "amount": 300.00,
                  "note": "Hotel share"
                }
                """.formatted(idA);

        mockMvc.perform(post("/api/groups/" + groupId + "/settlements")
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "wf1-settle-" + suffix)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settleBody))
                .andExpect(status().isCreated());

        // Verify balances: Alice +300, Bob 0, Charlie -300
        MvcResult balRes = mockMvc.perform(get("/api/groups/" + groupId + "/balances")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode balances = objectMapper.readTree(balRes.getResponse().getContentAsString())
                .get("data").get("balances");
        assertBalance(balances, idA, new BigDecimal("300.00"));
        assertBalance(balances, idB, new BigDecimal("0.00"));
        assertBalance(balances, idC, new BigDecimal("-300.00"));
    }

    @Test
    void workflow2_multipleExpensesEditDeleteAndRollbackConsistency() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String emailA = "wf2a." + suffix + "@test.com";
        String emailB = "wf2b." + suffix + "@test.com";
        String pw = "Pass1234!";

        long idA = registerUser("User A", emailA, pw);
        long idB = registerUser("User B", emailB, pw);
        String tokenA = loginUser(emailA, pw);

        long groupId = createGroup(tokenA, "WF2 Group");
        addMember(tokenA, groupId, emailB);

        long exp1Id = createEqualExpense(tokenA, groupId, "Exp1", "400.00", idA, idA, idB);
        long exp2Id = createEqualExpense(tokenA, groupId, "Exp2", "200.00", idB, idA, idB);

        // Edit exp1 from 400 to 600
        String editBody = """
                {
                  "description": "Exp1 Updated",
                  "amount": 600.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(idA, idA, idB);

        mockMvc.perform(put("/api/groups/" + groupId + "/expenses/" + exp1Id)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(600.00));

        // Attempt invalid edit (non-member payer) -> 400, existing splits must remain intact
        String invalidEditBody = """
                {
                  "description": "Bad Edit",
                  "amount": 999.00,
                  "paidByUserId": 999999,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(idA, idB);

        mockMvc.perform(put("/api/groups/" + groupId + "/expenses/" + exp1Id)
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidEditBody))
                .andExpect(status().isBadRequest());

        assertEquals(2, expenseSplitRepository.findAllByExpense_Id(exp1Id).size());
        assertEquals(new BigDecimal("600.00"), expenseRepository.findById(exp1Id).orElseThrow().getAmount());

        // Delete exp2 -> only exp1 remains, no orphan splits
        mockMvc.perform(delete("/api/groups/" + groupId + "/expenses/" + exp2Id)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        assertTrue(expenseRepository.findById(exp2Id).isEmpty());
        assertTrue(expenseSplitRepository.findAllByExpense_Id(exp2Id).isEmpty());

        MvcResult balRes = mockMvc.perform(get("/api/groups/" + groupId + "/balances")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode balances = objectMapper.readTree(balRes.getResponse().getContentAsString())
                .get("data").get("balances");
        assertBalance(balances, idA, new BigDecimal("300.00"));
        assertBalance(balances, idB, new BigDecimal("-300.00"));
    }

    @Test
    void workflow3_mixedSplitTypesSimplifyDebtsAndPartialSettlements() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String emailA = "wf3a." + suffix + "@test.com";
        String emailB = "wf3b." + suffix + "@test.com";
        String emailC = "wf3c." + suffix + "@test.com";
        String emailD = "wf3d." + suffix + "@test.com";
        String pw = "Pass1234!";

        long idA = registerUser("A", emailA, pw);
        long idB = registerUser("B", emailB, pw);
        long idC = registerUser("C", emailC, pw);
        long idD = registerUser("D", emailD, pw);

        String tokenA = loginUser(emailA, pw);
        String tokenC = loginUser(emailC, pw);

        long groupId = createGroup(tokenA, "WF3 Mixed Splits");
        addMember(tokenA, groupId, emailB);
        addMember(tokenA, groupId, emailC);
        addMember(tokenA, groupId, emailD);

        // EQUAL: A pays 400 for A, B, C, D -> each 100. A:+300, B:-100, C:-100, D:-100
        String equalExp = """
                {
                  "description": "Cab",
                  "amount": 400.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}, {"userId": %d}, {"userId": %d}]
                }
                """.formatted(idA, idA, idB, idC, idD);
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(equalExp))
                .andExpect(status().isCreated());

        // EXACT: B pays 500 -> C:300, D:200. B:+500, C:-300, D:-200
        String exactExp = """
                {
                  "description": "Tickets",
                  "amount": 500.00,
                  "paidByUserId": %d,
                  "splitType": "EXACT",
                  "participants": [
                    {"userId": %d, "shareAmount": 300.00},
                    {"userId": %d, "shareAmount": 200.00}
                  ]
                }
                """.formatted(idB, idC, idD);
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exactExp))
                .andExpect(status().isCreated());

        // PERCENTAGE: A pays 200 -> A:50%(100), B:50%(100). A:+100, B:-100
        String pctExp = """
                {
                  "description": "Snacks",
                  "amount": 200.00,
                  "paidByUserId": %d,
                  "splitType": "PERCENTAGE",
                  "participants": [
                    {"userId": %d, "percentage": 50.00},
                    {"userId": %d, "percentage": 50.00}
                  ]
                }
                """.formatted(idA, idA, idB);
        mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(pctExp))
                .andExpect(status().isCreated());

        // Totals: A:+400, B:+300, C:-400, D:-300 -> sum = 0
        mockMvc.perform(get("/api/groups/" + groupId + "/simplified-debts")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedPayments.length()").value(2));

        // C pays partial 150 to A
        String partial = """
                {"paidToUserId": %d, "amount": 150.00, "note": "Partial"}
                """.formatted(idA);
        mockMvc.perform(post("/api/groups/" + groupId + "/settlements")
                        .header("Authorization", "Bearer " + tokenC)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(partial))
                .andExpect(status().isCreated());

        MvcResult balRes = mockMvc.perform(get("/api/groups/" + groupId + "/balances")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode balances = objectMapper.readTree(balRes.getResponse().getContentAsString())
                .get("data").get("balances");
        assertBalance(balances, idA, new BigDecimal("250.00"));
        assertBalance(balances, idB, new BigDecimal("300.00"));
        assertBalance(balances, idC, new BigDecimal("-250.00"));
        assertBalance(balances, idD, new BigDecimal("-300.00"));
    }

    private long registerUser(String name, String email, String password) throws Exception {
        String body = """
                {"name": "%s", "email": "%s", "password": "%s"}
                """.formatted(name, email, password);
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    private String loginUser(String email, String password) throws Exception {
        String body = """
                {"email": "%s", "password": "%s"}
                """.formatted(email, password);
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("token").asText();
    }

    private long createGroup(String token, String name) throws Exception {
        String body = """
                {"name": "%s", "description": "E2E group"}
                """.formatted(name);
        MvcResult res = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    private void addMember(String adminToken, long groupId, String email) throws Exception {
        String body = """
                {"email": "%s"}
                """.formatted(email);
        mockMvc.perform(post("/api/groups/" + groupId + "/members")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    private long createEqualExpense(String token, long groupId, String desc, String amount,
                                    long paidBy, long u1, long u2) throws Exception {
        String body = """
                {
                  "description": "%s",
                  "amount": %s,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(desc, amount, paidBy, u1, u2);
        MvcResult res = mockMvc.perform(post("/api/groups/" + groupId + "/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("data").get("id").asLong();
    }

    private void assertBalance(JsonNode balances, long userId, BigDecimal expected) {
        for (JsonNode node : balances) {
            if (node.get("userId").asLong() == userId) {
                assertEquals(0, expected.compareTo(node.get("netBalance").decimalValue()),
                        "Balance mismatch for user " + userId);
                return;
            }
        }
        throw new AssertionError("User " + userId + " not found in balances");
    }
}
