package com.minibank.service;

import com.minibank.dto.AccountResponse;
import com.minibank.dto.ClientResponse;
import com.minibank.dto.ClientSummary;

import java.util.List;

public interface ClientService {
    ClientResponse registerClient(String name, String email);

    ClientResponse getClient(Long clientId);

    List<AccountResponse> getClientAccounts(Long clientId);

    List<ClientSummary> getClientSummaries();
}
