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
class Phase9AdvancedFeaturesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private GroupRepository groupRepository;
    @Autowired private GroupMemberRepository groupMemberRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User user1;
    private User user2;
    private Group group;
    private String token1;

    @BeforeEach
    void setUp() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String encoded = passwordEncoder.encode("Password@123");

        user1 = userRepository.save(new User("P9 User 1", "p9a." + suffix + "@test.com", encoded));
        user2 = userRepository.save(new User("P9 User 2", "p9b." + suffix + "@test.com", encoded));

        group = groupRepository.save(new Group("P9 Group " + suffix, "Phase 9", user1));
        groupMemberRepository.save(new GroupMember(group, user1, GroupRole.ADMIN));
        groupMemberRepository.save(new GroupMember(group, user2, GroupRole.MEMBER));

        token1 = jwtService.generateToken(user1.getEmail());

        createExpense("Coffee", "100.00", "Food", user1.getId());
        createExpense("Taxi", "400.00", "Transport", user2.getId());
        createExpense("Dinner", "800.00", "Food", user1.getId());
    }

    private void createExpense(String desc, String amount, String category, Long paidBy) throws Exception {
        String body = """
                {
                  "description": "%s",
                  "amount": %s,
                  "paidByUserId": %d,
                  "category": "%s",
                  "splitType": "EQUAL",
                  "participants": [{"userId": %d}, {"userId": %d}]
                }
                """.formatted(desc, amount, paidBy, category, user1.getId(), user2.getId());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void validationErrors_andMalformedJson_shouldReturn400WithApiResponse() throws Exception {
        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"\",\"amount\":-10}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.data.description").exists());

        mockMvc.perform(post("/api/groups/{groupId}/expenses", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void paginationSortingAndFiltering_shouldWorkAndRejectInvalidSortField() throws Exception {
        mockMvc.perform(get("/api/groups/{groupId}/expenses/paged", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .param("category", "Food")
                        .param("minAmount", "200.00")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "amount")
                        .param("sortDir", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].description").value("Dinner"));

        mockMvc.perform(get("/api/groups/{groupId}/expenses/paged", group.getId())
                        .header("Authorization", "Bearer " + token1)
                        .param("sortBy", "nonExistentField"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void openApiDocs_shouldBeAccessible() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists())
                .andExpect(jsonPath("$.info.title").value("SettleUp API"));
    }
}
