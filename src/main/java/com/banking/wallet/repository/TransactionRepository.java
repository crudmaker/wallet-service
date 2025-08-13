package com.banking.wallet.repository;

import com.banking.wallet.entity.WalletTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TransactionRepository extends JpaRepository<WalletTransaction, UUID> {
}
