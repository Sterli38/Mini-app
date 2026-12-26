package com.minibank.controller;

import com.minibank.dto.AccountResponse;
import com.minibank.dto.ClientResponse;
import com.minibank.dto.ClientSummary;
import com.minibank.dto.CreateClientRequest;
import com.minibank.service.ClientService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/clients")
public class ClientController {
    private final ClientService clientService;

    public ClientController(ClientService clientService) {
        this.clientService = clientService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClientResponse create(@RequestBody CreateClientRequest request) {
        return clientService.registerClient(request.getName(), request.getEmail());
    }

    @GetMapping
    public List<ClientSummary> getAll() {
        return clientService.getClientSummaries();
    }

    @GetMapping("/{id}")
    public ClientResponse getById(@PathVariable Long id) {
        return clientService.getClient(id);
    }

    @GetMapping("/{id}/accounts")
    public List<AccountResponse> getAccounts(@PathVariable Long id) {
        return clientService.getClientAccounts(id);
    }
}
