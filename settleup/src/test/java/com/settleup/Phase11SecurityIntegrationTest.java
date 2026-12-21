package com.settleup;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.settleup.entity.Expense;
import com.settleup.entity.Group;
import com.settleup.entity.GroupMember;
import com.settleup.entity.GroupRole;
import com.settleup.entity.SplitType;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.UserRepository;
import com.settleup.service.JwtService;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase11SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private GroupRepository groupRepository;

    @Autowired
    private GroupMemberRepository groupMemberRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private User admin;
    private User member;
    private User outsider;
    private Group group;
    private Expense adminExpense;
    private String adminToken;
    private String memberToken;
    private String outsiderToken;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Pass1234!");

        admin = userRepository.save(new User("Admin", "sec.admin." + suffix + "@test.com", encoded));
        member = userRepository.save(new User("Member", "sec.member." + suffix + "@test.com", encoded));
        outsider = userRepository.save(new User("Outsider", "sec.out." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("Secure Group", "Desc", admin));
        groupMemberRepository.save(new GroupMember(group, admin, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, member, GroupRole.MEMBER));

        adminExpense = expenseRepository.save(new Expense(
                "Admin Expense", new BigDecimal("100.00"), group, admin, admin, "Food", SplitType.EQUAL
        ));

        adminToken = jwtService.generateToken(admin.getEmail());
        memberToken = jwtService.generateToken(member.getEmail());
        outsiderToken = jwtService.generateToken(outsider.getEmail());
    }

    @Test
    void missingInvalidAndExpiredJwt_shouldReturn401() throws Exception {
        // Missing JWT
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        // Invalid JWT
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        // Expired JWT
        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String expiredToken = Jwts.builder()
                .subject(admin.getEmail())
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key)
                .compact();

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        // Valid JWT
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void nonMemberAccessToGroupResources_shouldReturn403() throws Exception {
        mockMvc.perform(get("/api/groups/" + group.getId())
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/groups/" + group.getId() + "/expenses")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/groups/" + group.getId() + "/balances")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/groups/" + group.getId() + "/simplified-debts")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/groups/" + group.getId() + "/settlements")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/groups/" + group.getId() + "/analytics")
                        .header("Authorization", "Bearer " + outsiderToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void memberAttemptingAdminOperations_shouldReturn403() throws Exception {
        String addBody = """
                {"email": "%s"}
                """.formatted(outsider.getEmail());

        mockMvc.perform(post("/api/groups/" + group.getId() + "/members")
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/groups/" + group.getId() + "/members/" + admin.getId())
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonCreatorMemberModifyingOrDeletingExpense_shouldReturn403() throws Exception {
        String editBody = """
                {
                  "description": "Tamper",
                  "amount": 50.00,
                  "paidByUserId": %d,
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}]
                }
                """.formatted(admin.getId(), admin.getId());

        mockMvc.perform(put("/api/groups/" + group.getId() + "/expenses/" + adminExpense.getId())
                        .header("Authorization", "Bearer " + memberToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/groups/" + group.getId() + "/expenses/" + adminExpense.getId())
                        .header("Authorization", "Bearer " + memberToken))
                .andExpect(status().isForbidden());
    }
}
