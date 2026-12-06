package com.securebank;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import com.securebank.account.AccountService;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class BankFlowTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountService service;

    @Test
    void transferFlowIsSecureAndIdempotent() throws Exception {
        String alice = customer("alice@test.com"), bob = customer("bob@test.com");
        String admin = login("admin@bank.local", "Admin@12345").get("accessToken").asText();
        String a = open(alice), b = open(bob);
        var deposit = Map.of("toAccount", a, "amount", 100);

        send(post("/api/admin/deposits").header("Idempotency-Key", "x"), alice, deposit, 403);
        send(post("/api/admin/deposits").header("Idempotency-Key", "d1"), admin, deposit, 200);

        var transfer = Map.of("fromAccount", a, "toAccount", b, "amount", 40);
        var first = send(post("/api/transfers").header("Idempotency-Key", "t1"), alice, transfer, 200);
        var retry = send(post("/api/transfers").header("Idempotency-Key", "t1"), alice, transfer, 200);
        assertEquals(first.get("id"), retry.get("id"));
        assertEquals(0, send(get("/api/accounts"), alice, null, 200).get(0).get("balance")
            .decimalValue().compareTo(new BigDecimal("60")));

        // Bob cannot spend or read Alice's account.
        send(post("/api/transfers").header("Idempotency-Key", "t2"), bob, transfer, 404);
        send(get("/api/accounts/" + a + "/transactions"), bob, null, 404);
        // Overdraft and negative amounts are rejected.
        send(post("/api/transfers").header("Idempotency-Key", "t3"), alice,
            Map.of("fromAccount", a, "toAccount", b, "amount", 1000), 422);
        send(post("/api/transfers").header("Idempotency-Key", "t4"), alice,
            Map.of("fromAccount", a, "toAccount", b, "amount", -5), 400);
        assertEquals(2, send(get("/api/accounts/" + a + "/transactions"), alice, null, 200).get("total").asInt());
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
    }

    @Test
    void concurrentTransfersCannotOverdraw() throws Exception {
        long owner = 9001;
        String a = service.open(owner).getAccountNumber(), b = service.open(owner).getAccountNumber();
        service.deposit(1L, a, new BigDecimal("50.00"), "seed-concurrent");

        var pool = Executors.newFixedThreadPool(10);
        List<Callable<Boolean>> jobs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String key = "c" + i;
            jobs.add(() -> {
                try { service.transfer(owner, a, b, new BigDecimal("10.00"), key); return true; }
                catch (com.securebank.common.ApiException e) { return false; }
            });
        }
        int succeeded = 0;
        for (var f : pool.invokeAll(jobs)) if (f.get()) succeeded++;
        pool.shutdown();
        assertEquals(5, succeeded);
    }

    @Test
    void refreshRotatesAndLockoutWorks() throws Exception {
        customer("carol@test.com");
        var tokens = login("carol@test.com", "Password@123");
        var body = Map.of("refreshToken", tokens.get("refreshToken").asText());
        send(post("/api/auth/refresh"), null, body, 200);
        send(post("/api/auth/refresh"), null, body, 401);

        for (int i = 0; i < 5; i++)
            send(post("/api/auth/login"), null, Map.of("email", "carol@test.com", "password", "wrong"), 401);
        send(post("/api/auth/login"), null, Map.of("email", "carol@test.com", "password", "Password@123"), 401);
    }

    private String customer(String email) throws Exception {
        send(post("/api/auth/register"), null, Map.of("email", email, "password", "Password@123"), 201);
        return login(email, "Password@123").get("accessToken").asText();
    }

    private JsonNode login(String email, String password) throws Exception {
        return send(post("/api/auth/login"), null, Map.of("email", email, "password", password), 200);
    }

    private String open(String token) throws Exception {
        return send(post("/api/accounts"), token, null, 201).get("accountNumber").asText();
    }

    private JsonNode send(MockHttpServletRequestBuilder request, String token, Object body, int expected) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        if (body != null) request.contentType("application/json").content(json.writeValueAsString(body));
        String response = mvc.perform(request).andExpect(status().is(expected)).andReturn().getResponse().getContentAsString();
        return json.readTree(response.isEmpty() ? "{}" : response);
    }
}
