package com.minibank.service;

import com.minibank.config.MiniBankProperties;
import com.minibank.kafka.TransactionEvent;
import org.springframework.context.ApplicationEventPublisher;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.exception.NotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Transaction;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class TransferServiceImpl implements TransferService {
    private static final Logger log = LoggerFactory.getLogger(TransferServiceImpl.class);

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final MiniBankProperties properties;
    private final ApplicationEventPublisher events;

    public TransferServiceImpl(AccountRepository accountRepository, TransactionRepository transactionRepository,
                               MiniBankProperties properties, ApplicationEventPublisher events) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.properties = properties;
        this.events = events;
    }

    @Override
    @Transactional
    public void transfer(Long fromAccountId, Long toAccountId, BigDecimal amount) {
        if (fromAccountId == null || toAccountId == null || amount == null) {
            throw new IllegalArgumentException("fromAccountId, toAccountId and amount are required");
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be positive");
        }
        if (fromAccountId.equals(toAccountId)) {
            throw new IllegalArgumentException("Cannot transfer to the same account");
        }

        Account from = findAccount(fromAccountId);
        Account to = findAccount(toAccountId);

        if (from.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Insufficient funds on account " + fromAccountId);
        }

        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        transactionRepository.save(new Transaction(from, amount.negate(), "TRANSFER_OUT"));
        transactionRepository.save(new Transaction(to, amount, "TRANSFER_IN"));
        events.publishEvent(TransactionEvent.create(fromAccountId, toAccountId, amount));

        if (amount.compareTo(properties.largeTransferThreshold()) >= 0) {
            log.info("Large transfer detected. Amount={}, threshold={}", amount, properties.largeTransferThreshold());
        }
    }

    private Account findAccount(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found: " + accountId));
    }
}
