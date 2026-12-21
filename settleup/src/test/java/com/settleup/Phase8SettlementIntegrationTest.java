package com.settleup;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.User;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase8SettlementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User userA;
    private User userB;
    private User outsider;
    private Group group;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Password@123");

        userA = userRepository.save(new User("User A", "sa." + suffix + "@test.com", encoded));
        userB = userRepository.save(new User("User B", "sb." + suffix + "@test.com", encoded));
        outsider = userRepository.save(new User("Outsider", "so." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("Settle Group " + suffix, "Phase 8", userA));
        groupMemberRepository.save(new GroupMember(group, userA, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, userB, GroupRole.MEMBER));

        tokenA = jwtService.generateToken(userA.getEmail());
        tokenB = jwtService.generateToken(userB.getEmail());

        // A pays 1000 for A and B equally -> B owes A 500
        String exp = """
                {
                  "description": "Hotel",
                  "amount": 1000.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(userA.getId(), userA.getId(), userB.getId());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(exp))
                .andExpect(status().isCreated());
    }

    @Test
    void partialFullDuplicateAndInvalidSettlements_shouldBehaveCorrectly() throws Exception {
        // Self-payment -> 400
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 100.00}
                                """.formatted(userB.getId())))
                .andExpect(status().isBadRequest());

        // Non-member recipient -> 400
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 100.00}
                                """.formatted(outsider.getId())))
                .andExpect(status().isBadRequest());

        // Exceeds outstanding debt (600 > 500) -> 400
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 600.00}
                                """.formatted(userA.getId())))
                .andExpect(status().isBadRequest());

        // Partial settlement 200 with Idempotency-Key -> 201
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 200.00, "note": "Part 1"}
                                """.formatted(userA.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.amount").value(200.00));

        // Duplicate request with same Idempotency-Key -> 409
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "idem-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 200.00, "note": "Part 1"}
                                """.formatted(userA.getId())))
                .andExpect(status().isConflict());

        // Remaining settlement 300 -> 201
        mockMvc.perform(post("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenB)
                        .header("Idempotency-Key", "idem-2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 300.00, "note": "Part 2"}
                                """.formatted(userA.getId())))
                .andExpect(status().isCreated());

        // Now simplified debts should be empty
        mockMvc.perform(get("/api/groups/{groupId}/simplified-debts", group.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedPayments.length()").value(0));

        // Settlement history has 2 records
        mockMvc.perform(get("/api/groups/{groupId}/settlements", group.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));
    }
}
