package com.settleup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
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

import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.Settlement;
import com.settleup.entity.SettlementStatus;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.SettlementRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.JwtService;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase6BalanceIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private SettlementRepository settlementRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User userA;
    private User userB;
    private User userC;
    private Group group;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Password@123");

        userA = userRepository.save(new User("User A", "a." + suffix + "@test.com", encoded));
        userB = userRepository.save(new User("User B", "b." + suffix + "@test.com", encoded));
        userC = userRepository.save(new User("User C", "c." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("Balance Group " + suffix, "Phase 6", userA));
        groupMemberRepository.save(new GroupMember(group, userA, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, userB, GroupRole.MEMBER));
        groupMemberRepository.save(new GroupMember(group, userC, GroupRole.MEMBER));

        tokenA = jwtService.generateToken(userA.getEmail());
        tokenB = jwtService.generateToken(userB.getEmail());
    }

    @Test
    void balances_shouldReflectExpensesEditsDeletesAndSettlements() throws Exception {
        // Scenario 1: A pays 900 for A, B, C equally -> A:+600, B:-300, C:-300
        String exp1 = """
                {
                  "description": "Dinner",
                  "amount": 900.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}, {"userId": %d}]
                }
                """.formatted(userA.getId(), userA.getId(), userB.getId(), userC.getId());

        MvcResult r1 = mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exp1))
                .andExpect(status().isCreated())
                .andReturn();
        long exp1Id = objectMapper.readTree(r1.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        assertGroupBalances(new BigDecimal("600.00"), new BigDecimal("-300.00"), new BigDecimal("-300.00"));

        // Scenario 2: B pays 600 for A and B equally -> A:+300, B:0, C:-300
        String exp2 = """
                {
                  "description": "Cab",
                  "amount": 600.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(userB.getId(), userA.getId(), userB.getId());

        MvcResult r2 = mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exp2))
                .andExpect(status().isCreated())
                .andReturn();
        long exp2Id = objectMapper.readTree(r2.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        assertGroupBalances(new BigDecimal("300.00"), new BigDecimal("0.00"), new BigDecimal("-300.00"));

        // Personal balances for A
        mockMvc.perform(get("/api/users/me/balances")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalNetBalance").value(300.00))
                .andExpect(jsonPath("$.data.totalReceivable").value(300.00))
                .andExpect(jsonPath("$.data.totalOwed").value(0.00));

        // Scenario 4: Edit exp2 from 600 to 400 -> A:+400, B:-100, C:-300
        String exp2Edit = """
                {
                  "description": "Cab Updated",
                  "amount": 400.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(userB.getId(), userA.getId(), userB.getId());

        mockMvc.perform(put("/api/groups/{groupId}/expenses/{expenseId}", group.getId(), exp2Id)
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exp2Edit))
                .andExpect(status().isOk());

        assertGroupBalances(new BigDecimal("400.00"), new BigDecimal("-100.00"), new BigDecimal("-300.00"));

        // Scenario 6: Settlement C pays A 300 -> A:+100, B:-100, C:0
        settlementRepository.save(new Settlement(
                group, userC, userA, userC,
                new BigDecimal("300.00"), SettlementStatus.COMPLETED, "Repay", null
        ));
        assertGroupBalances(new BigDecimal("100.00"), new BigDecimal("-100.00"), new BigDecimal("0.00"));

        // Scenario 5: Delete exp1 (900) -> remaining is exp2 (400 paid by B for A & B) + settlement (C->A 300)
        // A: paid 0, share 200, sPaid 0, sRec 300 => -500
        // B: paid 400, share 200 => +200
        // C: sPaid 300 => +300
        mockMvc.perform(delete("/api/groups/{groupId}/expenses/{expenseId}", group.getId(), exp1Id)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk());

        assertGroupBalances(new BigDecimal("-500.00"), new BigDecimal("200.00"), new BigDecimal("300.00"));
    }

    private void assertGroupBalances(BigDecimal expectedA, BigDecimal expectedB, BigDecimal expectedC)
            throws Exception {
        MvcResult result = mockMvc.perform(get("/api/groups/{groupId}/balances", group.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode balances = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("data").get("balances");

        BigDecimal sum = BigDecimal.ZERO;
        for (JsonNode b : balances) {
            long uid = b.get("userId").asLong();
            BigDecimal net = b.get("netBalance").decimalValue();
            sum = sum.add(net);
            if (uid == userA.getId()) {
                assertEquals(0, expectedA.compareTo(net));
            } else if (uid == userB.getId()) {
                assertEquals(0, expectedB.compareTo(net));
            } else if (uid == userC.getId()) {
                assertEquals(0, expectedC.compareTo(net));
            }
        }
        assertEquals(0, BigDecimal.ZERO.compareTo(sum));
    }
}
