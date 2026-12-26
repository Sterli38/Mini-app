package com.minibank.service;

import com.minibank.dto.AccountResponse;

public interface AccountService {
    AccountResponse openAccount(Long clientId, String accountNumber);

    AccountResponse getAccount(Long accountId);
}
