package com.umut.walletapi;

import com.jayway.jsonpath.JsonPath;
import com.umut.walletapi.dto.TransferRequest;
import com.umut.walletapi.exception.BusinessRuleException;
import com.umut.walletapi.repository.AccountRepository;
import com.umut.walletapi.service.TransferService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class ConcurrentTransferTest extends IntegrationTestBase {

    @Autowired
    TransferService transferService;

    @Autowired
    AccountRepository accountRepository;

    @Test
    void ayniAndaGelenTransferlerBakiyeyiBozmaz() throws Exception {
        String token = registerAndLogin();
        long userId = currentUserId(token);
        long from = createAccount(token);
        long to = createAccount(token);
        deposit(token, from, "1000");

        int[] sonuc = runConcurrently(50, () -> transferService.transfer(
                new TransferRequest(from, to, new BigDecimal("10")),
                UUID.randomUUID().toString(), userId));

        assertThat(sonuc[0]).isEqualTo(50);                      // 50 transferin hepsi geçti
        assertThat(balance(from)).isEqualByComparingTo("500");   // 1000 - 50 x 10
        assertThat(balance(to)).isEqualByComparingTo("500");
    }

    @Test
    void ayniAndaGelenTransferlerBakiyeyiAsamaz() throws Exception {
        String token = registerAndLogin();
        long userId = currentUserId(token);
        long from = createAccount(token);
        long to = createAccount(token);
        deposit(token, from, "100");

        int[] sonuc = runConcurrently(30, () -> transferService.transfer(
                new TransferRequest(from, to, new BigDecimal("10")),
                UUID.randomUUID().toString(), userId));

        assertThat(sonuc[0]).isEqualTo(10);                      // sadece 10 tanesi geçebilir
        assertThat(sonuc[1]).isEqualTo(20);                      // 20 tanesi "Yetersiz bakiye"
        assertThat(balance(from)).isEqualByComparingTo("0");     // asla eksiye düşmez
        assertThat(balance(to)).isEqualByComparingTo("100");
    }

    /** Görevi aynı anda 'count' kez çalıştırır. Dönen dizi: [başarılı, iş kuralıyla reddedilen]. */
    private int[] runConcurrently(int count, Callable<?> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            futures.add(pool.submit(() -> {
                startGate.await();          // herkes hazır olana kadar bekle
                return task.call();
            }));
        }
        startGate.countDown();              // hepsini aynı anda başlat

        int ok = 0;
        int rejected = 0;
        for (Future<?> f : futures) {
            try {
                f.get(30, TimeUnit.SECONDS);
                ok++;
            } catch (ExecutionException e) {
                if (e.getCause() instanceof BusinessRuleException) {
                    rejected++;
                } else {
                    throw e;
                }
            }
        }
        pool.shutdown();
        return new int[]{ok, rejected};
    }

    private BigDecimal balance(long accountId) {
        return accountRepository.findById(accountId).orElseThrow().getBalance();
    }

    private long currentUserId(String token) throws Exception {
        String body = mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}