package com.banking.wallet.service;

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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletService {

    private final WalletRepository walletRepository;
    private final TransactionRepository transactionRepository;

    @Transactional(readOnly = true)
    public Wallet getWalletBalance(UUID walletId) {
        return walletRepository.findById(walletId)
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", walletId)));
    }

    public void performOperation(WalletOperationRequest request) {
        try {
            createInitialTransaction(request);
        } catch (DataIntegrityViolationException e) {
            log.warn("TransactionId {} already exists.", request.transactionId());
            return;
        }

        try {
            processWalletUpdate(request);
            updateTransactionStatus(request.transactionId(), TransactionStatus.COMPLETED);
        } catch (RuntimeException e) {
            log.error("Transaction {} failed with error: {}", request.transactionId(), e.getMessage());
            updateTransactionStatus(request.transactionId(), TransactionStatus.FAILED);
            throw e;
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createInitialTransaction(WalletOperationRequest request) {
        WalletTransaction transaction = WalletTransaction.builder()
                .transactionId(request.transactionId())
                .walletId(request.walletId())
                .operationType(request.operationType())
                .amount(request.amount())
                .status(TransactionStatus.PROCESSING)
                .build();
        transactionRepository.save(transaction);
    }

    @Transactional
    public void processWalletUpdate(WalletOperationRequest request) {
        UUID walletId = request.walletId();
        Wallet wallet = walletRepository.findByIdForUpdate(request.walletId())
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", walletId)));

        BigDecimal oldBalance = wallet.getBalance();
        BigDecimal amount = request.amount();
        OperationType operationType = request.operationType();

        if (operationType == OperationType.WITHDRAW && oldBalance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(String.format("Insufficient funds for wallet %s", walletId));
        }

        BigDecimal newBalance = operationType == OperationType.DEPOSIT ?
                oldBalance.add(amount) : oldBalance.subtract(amount);
        wallet.setBalance(newBalance);

        walletRepository.save(wallet);
    }

    @Transactional
    public void updateTransactionStatus(UUID transactionId, TransactionStatus status) {
        WalletTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalStateException("Transaction not found for status update: %s".formatted(transactionId)));
        transaction.setStatus(status);
        transactionRepository.save(transaction);
    }
}