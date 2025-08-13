package com.banking.wallet.dto;

import com.banking.wallet.entity.enums.OperationType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.UUID;

public record WalletOperationRequest(

        @NotNull
        UUID transactionId,

        @NotNull
        UUID walletId,

        @NotNull
        OperationType operationType,

        @NotNull
        @Positive
        BigDecimal amount
) {
}

