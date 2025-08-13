package com.banking.wallet.service;

import com.banking.wallet.entity.Wallet;
import com.banking.wallet.entity.enums.OperationType;
import com.banking.wallet.exception.InsufficientFundsException;
import com.banking.wallet.exception.OperationConflictException;
import com.banking.wallet.exception.WalletNotFoundException;
import com.banking.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WalletService {

    private final WalletRepository walletRepository;

    @Transactional
    public void performOperation(UUID walletId, OperationType type, BigDecimal amount) {
        Wallet wallet = findWalletById(walletId);
        BigDecimal oldBalance = wallet.getBalance();

        if (type == OperationType.DEPOSIT) {
            wallet.setBalance(oldBalance.add(amount));
            log.info("DEPOSIT: WalletId={}, Amount={}, OldBalance={}, NewBalance={}",
                    walletId, amount, oldBalance, wallet.getBalance());

        } else if (type == OperationType.WITHDRAW) {
            if (oldBalance.compareTo(amount) < 0) {
                log.warn("WITHDRAW_FAIL (Insufficient Funds): WalletId={}, Requested={}, Available={}",
                        walletId, amount, oldBalance);
                throw new InsufficientFundsException(
                        String.format("Insufficient funds for wallet %s. Required: %s, Available: %s",
                                walletId, amount, oldBalance)
                );
            }
            wallet.setBalance(oldBalance.subtract(amount));
            log.info("WITHDRAW: WalletId={}, Amount={}, OldBalance={}, NewBalance={}",
                    walletId, amount, oldBalance, wallet.getBalance());
        }

        try {
            walletRepository.save(wallet);
        } catch (ObjectOptimisticLockingFailureException e) {
            log.warn("CONFLICT: WalletId={}, OperationType={}. Concurrent update detected.", walletId, type);
            throw new OperationConflictException(
                    String.format("Operation failed for wallet %s due to a concurrent update.", walletId)
            );
        }
    }

    @Transactional(readOnly = true)
    public Wallet getWalletBalance(UUID walletId) {
        return findWalletById(walletId);
    }

    private Wallet findWalletById(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> {
                    log.warn("NOT_FOUND: Attempted to find wallet with non-existent id={}", walletId);
                    return new WalletNotFoundException(String.format("Wallet not found with id: %s", walletId));
                });
    }
}
