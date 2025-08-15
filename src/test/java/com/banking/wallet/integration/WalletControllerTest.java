package com.banking.wallet.integration;

import com.banking.wallet.BaseIntegrationTest;
import com.banking.wallet.dto.WalletOperationRequest;
import com.banking.wallet.entity.Wallet;
import com.banking.wallet.entity.enums.OperationType;
import com.banking.wallet.repository.WalletRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
@Sql(scripts = "/sql/cleanup.sql", executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class WalletControllerTest extends BaseIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private WalletRepository walletRepository;

    private final UUID KNOWN_WALLET_ID = UUID.fromString("73f7639e-235e-4194-8178-98586c58e7ab");
    private final UUID UNKNOWN_WALLET_ID = UUID.randomUUID();

    @Test
    @DisplayName("GET: should return 200 OK and wallet details when wallet exists")
    @Sql("/sql/data.sql")
    void getWallet_whenExists_shouldReturn200() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/{walletId}", KNOWN_WALLET_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.walletId").value(KNOWN_WALLET_ID.toString()))
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    @Test
    @DisplayName("GET: should return 404 Not Found when wallet does not exist")
    void getWallet_whenNotFound_shouldReturn404() throws Exception {
        mockMvc.perform(get("/api/v1/wallets/{walletId}", UNKNOWN_WALLET_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST: should return 200 OK and update balance on successful deposit")
    @Sql("/sql/data.sql") // Подготавливаем кошелек с балансом 1000
    void performOperation_onSuccessfulDeposit_shouldReturn200() throws Exception {
        // given
        WalletOperationRequest request = new WalletOperationRequest(KNOWN_WALLET_ID, OperationType.DEPOSIT, new BigDecimal("500.50"));
        UUID idempotencyKey = UUID.randomUUID();

        // when
        mockMvc.perform(post("/api/v1/wallet")
                        .header("Idempotency-Key", idempotencyKey.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(1500.50));

        // then: Проверяем состояние напрямую в базе данных
        Optional<Wallet> updatedWalletOpt = walletRepository.findById(KNOWN_WALLET_ID);
        assertThat(updatedWalletOpt).isPresent();
        // Сравниваем BigDecimal через compareTo
        assertThat(updatedWalletOpt.get().getBalance()).isEqualByComparingTo("1500.50");
    }

    @Test
    @DisplayName("POST: should return 404 Not Found if wallet does not exist")
    void performOperation_whenWalletNotFound_shouldReturn404() throws Exception {
        // given
        WalletOperationRequest request = new WalletOperationRequest(UNKNOWN_WALLET_ID, OperationType.DEPOSIT, new BigDecimal("500"));
        UUID idempotencyKey = UUID.randomUUID();

        // when & then
        mockMvc.perform(post("/api/v1/wallet")
                        .header("Idempotency-Key", idempotencyKey.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }
}
