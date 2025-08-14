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

    // Этот метод-оркестратор больше не транзакционный
    public void performOperation(WalletOperationRequest request) {
        try {
            createInitialTransaction(request);
        } catch (DataIntegrityViolationException e) {
            log.warn("TransactionId {} already exists.", request.transactionId());
            return;
        }

        // 2. Пытаемся выполнить основную логику.
        try {
            Wallet updatedWallet = processWalletUpdate(request);
            // 3. В случае успеха - обновляем статус на COMPLETED
            updateTransactionStatus(request.transactionId(), updatedWallet, TransactionStatus.COMPLETED);
        } catch (InsufficientFundsException | WalletNotFoundException e) {
            // 4. В случае ожидаемой ошибки - обновляем статус на FAILED
            log.error("FAILED_OPERATION: Transaction {} failed with error: {}", request.transactionId(), e.getMessage());
            updateTransactionStatus(request.transactionId(), null, TransactionStatus.FAILED);
            // И пробрасываем ошибку дальше, чтобы контроллер вернул правильный HTTP-статус
            throw e;
        }
    }

    // Транзакция для создания "следа" операции
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createInitialTransaction(WalletOperationRequest request) {
        WalletTransaction transaction = WalletTransaction.builder()
                .transactionId(request.transactionId())
                .operationType(request.operationType())
                .amount(request.amount())
                .status(TransactionStatus.PROCESSING)
                .build();
        transactionRepository.save(transaction);
    }

    // Основная бизнес-логика в своей транзакции
    @Transactional
    public Wallet processWalletUpdate(WalletOperationRequest request) {
        Wallet wallet = walletRepository.findByIdForUpdate(request.walletId())
                .orElseThrow(() -> new WalletNotFoundException(String.format("Wallet not found with id: %s", request.walletId())));
        BigDecimal oldBalance = wallet.getBalance();

        if (request.operationType() == OperationType.WITHDRAW && oldBalance.compareTo(request.amount()) < 0) {
            throw new InsufficientFundsException(String.format("Insufficient funds for wallet %s", request.walletId()));
        }

        BigDecimal newBalance = request.operationType() == OperationType.DEPOSIT ?
                oldBalance.add(request.amount()) : oldBalance.subtract(request.amount());
        wallet.setBalance(newBalance);

        return walletRepository.save(wallet);
    }

    // Транзакция для обновления финального статуса
    @Transactional
    public void updateTransactionStatus(UUID transactionId, Wallet wallet, TransactionStatus status) {
        WalletTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new IllegalStateException("Transaction not found for status update: " + transactionId));
        transaction.setWallet(wallet);
        transaction.setStatus(status);
        transactionRepository.save(transaction);
    }
}