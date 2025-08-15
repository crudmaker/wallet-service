package com.banking.wallet.service;

import com.banking.wallet.dto.WalletOperationRequest;
import com.banking.wallet.entity.Wallet;
import com.banking.wallet.entity.enums.TransactionStatus;
import com.banking.wallet.exception.DuplicateRequestException;
import com.banking.wallet.exception.WalletNotFoundException;
import com.banking.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionService transactionService;

    @Transactional(readOnly = true)
    public Wallet getWallet(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", walletId)));
    }

    public Wallet performOperation(WalletOperationRequest request, UUID idempotencyKey) {
        if (!walletRepository.existsById(request.walletId())) {
            log.warn("Wallet with id={} not found.", request.walletId());
            throw new WalletNotFoundException(String.format("Wallet not found with id: %s", request.walletId()));
        }

        try {
            transactionService.createInitialTransaction(request, idempotencyKey);
        } catch (DataIntegrityViolationException e) {
            log.warn("Idempotency key {} already processed.", idempotencyKey);
            throw new DuplicateRequestException(
                    String.format("Request with idempotency key %s has already been processed.", idempotencyKey)
            );
        }

        Wallet updatedWallet;
        try {
            updatedWallet = transactionService.processWalletUpdate(request);
            transactionService.updateTransactionStatus(idempotencyKey, TransactionStatus.COMPLETED);
        } catch (RuntimeException e) {
            log.error("Transaction {} failed with error: {}", idempotencyKey, e.getMessage());
            transactionService.updateTransactionStatus(idempotencyKey, TransactionStatus.FAILED);
            throw e;
        }

        return updatedWallet;
    }
}