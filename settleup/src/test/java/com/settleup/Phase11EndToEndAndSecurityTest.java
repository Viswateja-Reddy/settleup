package com.settleup;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Date;
import java.util.UUID;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class Phase11EndToEndAndSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Test
    void fullWorkflowAndSecurityChecks_shouldPassEndToEnd() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String email1 = "e2e1." + suffix + "@test.com";
        String email2 = "e2e2." + suffix + "@test.com";
        String email3 = "e2e3." + suffix + "@test.com";
        String pass = "StrongPass@123";

        long u1 = register(email1, "Alice", pass);
        long u2 = register(email2, "Bob", pass);
        long u3 = register(email3, "Charlie", pass);

        String token1 = login(email1, pass);
        String token2 = login(email2, pass);
        String token3 = login(email3, pass);

        // Security checks: Missing, Invalid, Expired JWT -> 401
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer invalid.jwt.token"))
                .andExpect(status().isUnauthorized());

        SecretKey key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(jwtSecret));
        String expiredToken = Jwts.builder()
                .subject(email1)
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(key)
                .compact();
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + expiredToken))
                .andExpect(status().isUnauthorized());

        // Create group
        MvcResult groupRes = mockMvc.perform(post("/api/groups")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Goa Trip","description":"E2E"}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long groupId = objectMapper.readTree(groupRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // Add u2 (MEMBER)
        mockMvc.perform(post("/api/groups/{groupId}/members", groupId)
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email2 + "\"}"))
                .andExpect(status().isCreated());

        // MEMBER (u2) attempting ADMIN operation (add u3) -> 403
        mockMvc.perform(post("/api/groups/{groupId}/members", groupId)
                        .header("Authorization", "Bearer " + token2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email3 + "\"}"))
                .andExpect(status().isForbidden());

        // Non-member (u3) accessing group -> 403
        mockMvc.perform(get("/api/groups/{groupId}/balances", groupId)
                        .header("Authorization", "Bearer " + token3))
                .andExpect(status().isForbidden());

        // u1 creates expense 1000.00 split equally between u1 and u2
        MvcResult expRes = mockMvc.perform(post("/api/groups/{groupId}/expenses", groupId)
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Villa",
                                  "amount": 1000.00,
                                  "paidByUserId": %d,
                                  "splitType": "EQUAL",
                                  "participants": [{"userId": %d}, {"userId": %d}]
                                }
                                """.formatted(u1, u1, u2)))
                .andExpect(status().isCreated())
                .andReturn();
        long expId = objectMapper.readTree(expRes.getResponse().getContentAsString())
                .get("data").get("id").asLong();

        // u2 (neither creator nor payer nor admin) cannot delete u1's expense -> 403
        mockMvc.perform(delete("/api/groups/{groupId}/expenses/{expId}", groupId, expId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isForbidden());

        // Check simplified debts: Bob -> Alice 500.00
        mockMvc.perform(get("/api/groups/{groupId}/simplified-debts", groupId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedPayments[0].fromUserId").value(u2))
                .andExpect(jsonPath("$.data.suggestedPayments[0].toUserId").value(u1))
                .andExpect(jsonPath("$.data.suggestedPayments[0].amount").value(500.00));

        // Bob settles 500.00 to Alice
        mockMvc.perform(post("/api/groups/{groupId}/settlements", groupId)
                        .header("Authorization", "Bearer " + token2)
                        .header("Idempotency-Key", "e2e-settle-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"paidToUserId": %d, "amount": 500.00, "note": "Full settle"}
                                """.formatted(u1)))
                .andExpect(status().isCreated());

        // Final balances: all settled
        mockMvc.perform(get("/api/groups/{groupId}/simplified-debts", groupId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedPayments.length()").value(0));
    }

    private long register(String email, String name, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"%s","email":"%s","password":"%s"}
                                """.formatted(name, email, password)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("id").asLong();
    }

    private String login(String email, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"%s"}
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .get("data").get("token").asString();
    }
}
