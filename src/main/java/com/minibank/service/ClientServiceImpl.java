package com.minibank.service;

import com.minibank.dto.AccountResponse;
import com.minibank.dto.ClientResponse;
import com.minibank.dto.ClientSummary;
import com.minibank.exception.AlreadyExistsException;
import com.minibank.exception.NotFoundException;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ClientServiceImpl implements ClientService {
    private final ClientRepository clientRepository;
    private final AccountRepository accountRepository;

    public ClientServiceImpl(ClientRepository clientRepository, AccountRepository accountRepository) {
        this.clientRepository = clientRepository;
        this.accountRepository = accountRepository;
    }

    @Override
    public ClientResponse registerClient(String name, String email) {
        if (name == null || name.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("name and email are required");
        }
        if (clientRepository.existsByEmail(email)) {
            throw new AlreadyExistsException("Client with email already exists: " + email);
        }

        try {
            Client client = clientRepository.saveAndFlush(new Client(name, email));
            return ClientResponse.from(client);
        } catch (DataIntegrityViolationException e) {
            if (UniqueViolation.isCause(e)) {
                throw new AlreadyExistsException("Client with email already exists: " + email);
            }
            throw e;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ClientResponse getClient(Long clientId) {
        return ClientResponse.from(findClient(clientId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AccountResponse> getClientAccounts(Long clientId) {
        findClient(clientId);
        return accountRepository.findByClientId(clientId)
                .stream()
                .map(AccountResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClientSummary> getClientSummaries() {
        return clientRepository.findAllWithAccounts()
                .stream()
                .map(c -> new ClientSummary(c.getId(), c.getName(), c.getAccounts().size()))
                .toList();
    }

    private Client findClient(Long clientId) {
        return clientRepository.findById(clientId)
                .orElseThrow(() -> new NotFoundException("Client not found: " + clientId));
    }
}
