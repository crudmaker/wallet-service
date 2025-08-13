package com.banking.wallet.dto;

import com.banking.wallet.entity.Wallet;

import java.math.BigDecimal;
import java.util.UUID;

public record WalletBalanceResponse(
        UUID walletId,
        BigDecimal balance
) {
    public static WalletBalanceResponse walletToDto(Wallet wallet) {
        return new WalletBalanceResponse(
                wallet.getId(),
                wallet.getBalance()
        );
    }
}
