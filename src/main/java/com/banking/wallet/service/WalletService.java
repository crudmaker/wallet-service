package com.banking.wallet.service;

import com.banking.wallet.config.IdempotencyProperties;
import com.banking.wallet.dto.WalletOperationRequest;
import com.banking.wallet.entity.Wallet;
import com.banking.wallet.entity.WalletTransaction;
import com.banking.wallet.entity.enums.OperationType;
import com.banking.wallet.entity.enums.TransactionStatus;
import com.banking.wallet.exception.InsufficientFundsException;
import com.banking.wallet.exception.WalletNotFoundException;
import com.banking.wallet.repository.TransactionRepository;
import com.banking.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final IdempotencyProperties idempotencyProperties;

    @Transactional
    public Wallet createWallet() {
        Wallet newWallet = new Wallet();
        newWallet.setBalance(BigDecimal.ZERO);
        Wallet savedWallet = walletRepository.save(newWallet);
        log.info("New wallet created with id={}", savedWallet.getId());
        return savedWallet;
    }

    @Transactional(readOnly = true)
    public Wallet getWalletBalance(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", walletId)));
    }

    public void performOperation(WalletOperationRequest request) {
        final String idempotencyKey = idempotencyProperties.keyPrefix() + request.transactionId().toString();

        if (redisTemplate.hasKey(idempotencyKey)) {
            log.info("Idempotency key {} found in cache. Request is a duplicate.", request.transactionId());
            return;
        }

        Optional<WalletTransaction> dbTransaction = transactionRepository.findById(request.transactionId());
        if (dbTransaction.isPresent()) {
            redisTemplate.opsForValue().set(idempotencyKey, TransactionStatus.COMPLETED.name(),
                                              idempotencyProperties.ttlHours(), TimeUnit.HOURS);
            return;
        }

        executeNewTransaction(request);

        redisTemplate.opsForValue().set(idempotencyKey, TransactionStatus.COMPLETED.name(),
                                            idempotencyProperties.ttlHours(), TimeUnit.HOURS);
        log.info("Idempotency key {} cached after successful transaction.", request.transactionId());
    }

    @Transactional
    public void executeNewTransaction(WalletOperationRequest request) {
        WalletTransaction transaction = getWalletTransaction(request);

        Wallet wallet = walletRepository.findByIdForUpdate(request.walletId())
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", request.walletId())));

        BigDecimal oldBalance = wallet.getBalance();

        if (request.operationType() == OperationType.DEPOSIT) {
            wallet.setBalance(oldBalance.add(request.amount()));
            log.info("DEPOSIT: WalletId={}, Amount={}, OldBalance={}, NewBalance={}",
                    wallet.getId(), request.amount(), oldBalance, wallet.getBalance());
        } else {
            if (oldBalance.compareTo(request.amount()) < 0) {
                log.warn("WITHDRAW_FAIL (Insufficient Funds): WalletId={}, Requested={}, Available={}",
                                                            wallet.getId(), request.amount(), oldBalance);
                throw new InsufficientFundsException(
                        String.format("Insufficient funds for wallet %s. Required: %s, Available: %s",
                                                            wallet.getId(), request.amount(), oldBalance));
            }
            wallet.setBalance(oldBalance.subtract(request.amount()));
            log.info("WITHDRAW: WalletId={}, Amount={}, OldBalance={}, NewBalance={}",
                            wallet.getId(), request.amount(), oldBalance, wallet.getBalance());
        }
        walletRepository.save(wallet);

        transaction.setWallet(wallet);
        transaction.setStatus(TransactionStatus.COMPLETED);
        transactionRepository.save(transaction);
    }

    private WalletTransaction getWalletTransaction(WalletOperationRequest request) {
        log.info("Processing new transactionId {}", request.transactionId());

        WalletTransaction transaction = WalletTransaction.builder()
                .transactionId(request.transactionId())
                .operationType(request.operationType())
                .amount(request.amount())
                .status(TransactionStatus.PROCESSING)
                .build();
        try {
            transactionRepository.save(transaction);
        } catch (DataIntegrityViolationException e) {
            log.warn("Another thread already created transaction {}. Halting execution.", request.transactionId());
            throw new IllegalStateException("Duplicate transaction detected during race condition", e);
        }
        return transaction;
    }
}