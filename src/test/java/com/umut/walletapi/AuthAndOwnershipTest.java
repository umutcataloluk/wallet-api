package com.umut.walletapi;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthAndOwnershipTest extends IntegrationTestBase {

    @Test
    void tokenOlmadanIstek401Doner() throws Exception {
        mockMvc.perform(get("/accounts"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void yanlisSifreIle401Doner() throws Exception {
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"yok@test.com\",\"password\":\"yanlis123\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenIleKendiBilgileriniGorur() throws Exception {
        String token = registerAndLogin();
        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").exists());
    }

    @Test
    void baskasininHesabinaErisemez() throws Exception {
        String ali = registerAndLogin();
        String ayse = registerAndLogin();
        long aliHesap = createAccount(ali);
        long ayseHesap = createAccount(ayse);
        deposit(ali, aliHesap, "100");

        // Ayşe, Ali'nin hesabını göremez
        mockMvc.perform(get("/accounts/" + aliHesap).header("Authorization", "Bearer " + ayse))
                .andExpect(status().isForbidden());

        // Ayşe, Ali'nin hesabından para çekemez
        mockMvc.perform(post("/transfers")
                        .header("Authorization", "Bearer " + ayse)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fromAccountId\":%d,\"toAccountId\":%d,\"amount\":50}"
                                .formatted(aliHesap, ayseHesap)))
                .andExpect(status().isForbidden());
    }
}