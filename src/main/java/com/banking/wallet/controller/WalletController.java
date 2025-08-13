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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("api/v1")
@RequiredArgsConstructor
public class WalletController {

    private final WalletService walletService;

    @PostMapping("/wallet")
    public ResponseEntity<Void> performWalletOperation(@Valid @RequestBody WalletOperationRequest request) {
        walletService.performOperation(request);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/wallets/{WALLET_UUID}")
    public ResponseEntity<WalletBalanceResponse> getWalletById(@PathVariable UUID walletId) {
        Wallet wallet = walletService.getWalletBalance(walletId);
        return ResponseEntity.ok(WalletBalanceResponse.walletToDto(wallet));
    }
}