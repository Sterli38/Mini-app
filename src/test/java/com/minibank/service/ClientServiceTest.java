package com.minibank.service;

import com.minibank.dto.AccountResponse;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ClientServiceTest {
    @Mock
    private ClientRepository clientRepository;

    @Mock
    private AccountRepository accountRepository;

    private ClientServiceImpl clientService;

    @BeforeEach
    void setUp() {
        clientService = new ClientServiceImpl(
                clientRepository,
                accountRepository
        );
    }

    @Test
    @DisplayName("Получение пустого списка счетов существующего клиента")
    void shouldReturnEmptyListWhenClientHasNoAccounts() {
        long clientId = 1;
        Client client = new Client("Jon", "jon@mail.ru");

        Mockito.when(clientRepository.findById(clientId)).thenReturn(Optional.of(client));
        Mockito.when(accountRepository.findByClientId(clientId)).thenReturn(List.of());

        List<AccountResponse> accounts = clientService.getClientAccounts(clientId);

        Assertions.assertTrue(accounts.isEmpty());

        Mockito.verify(clientRepository).findById(clientId);
        Mockito.verify(accountRepository).findByClientId(clientId);

        Mockito.verifyNoMoreInteractions(clientRepository, accountRepository);
    }
}
