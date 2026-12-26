package com.minibank.service;

import com.minibank.dto.AccountResponse;
import com.minibank.exception.AlreadyExistsException;
import com.minibank.exception.NotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountServiceImpl implements AccountService {
    private static final int ACCOUNT_NUMBER_MAX_LENGTH = 34;

    private final AccountRepository accountRepository;
    private final ClientRepository clientRepository;

    public AccountServiceImpl(AccountRepository accountRepository, ClientRepository clientRepository) {
        this.accountRepository = accountRepository;
        this.clientRepository = clientRepository;
    }

    @Override
    @Transactional
    public AccountResponse openAccount(Long clientId, String accountNumber) {
        if (clientId == null || accountNumber == null || accountNumber.isBlank()) {
            throw new IllegalArgumentException("clientId and accountNumber are required");
        }
        if (accountNumber.length() > ACCOUNT_NUMBER_MAX_LENGTH) {
            throw new IllegalArgumentException("accountNumber must be at most " + ACCOUNT_NUMBER_MAX_LENGTH + " characters");
        }

        Client client = clientRepository.findById(clientId)
                .orElseThrow(() -> new NotFoundException("Client not found: " + clientId));

        if (accountRepository.existsByAccountNumber(accountNumber)) {
            throw new AlreadyExistsException("Account number already exists: " + accountNumber);
        }

        try {
            Account account = accountRepository.saveAndFlush(new Account(client, accountNumber));
            return AccountResponse.from(account);
        } catch (DataIntegrityViolationException exception) {
            if (UniqueViolation.isCause(exception)) {
                throw new AlreadyExistsException("Account number already exists: " + accountNumber);
            }
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long accountId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account not found: " + accountId));
        return AccountResponse.from(account);
    }
}
