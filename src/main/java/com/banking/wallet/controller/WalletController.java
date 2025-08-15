package com.banking.wallet.controller;

import com.banking.wallet.dto.WalletOperationRequest;
import com.banking.wallet.dto.WalletBalanceResponse;
import com.banking.wallet.entity.Wallet;
import com.banking.wallet.service.WalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("api/v1")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @PostMapping("/wallet")
    public ResponseEntity<WalletBalanceResponse> performWalletOperation(
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody WalletOperationRequest request) {
        Wallet wallet = walletService.performOperation(request, idempotencyKey);
        return ResponseEntity.ok(WalletBalanceResponse.walletToDto(wallet));
    }

    @GetMapping("/wallets/{walletUuid}")
    public ResponseEntity<WalletBalanceResponse> getWalletById(@PathVariable UUID walletUuid) {
        Wallet wallet = walletService.getWallet(walletUuid);
        return ResponseEntity.ok(WalletBalanceResponse.walletToDto(wallet));
    }
}