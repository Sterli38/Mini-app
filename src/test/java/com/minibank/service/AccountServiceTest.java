package com.minibank.service;

import com.minibank.exception.NotFoundException;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class AccountServiceTest {
    @Mock
    private AccountRepository accountRepository;
    @Mock
    private ClientRepository clientRepository;
    @InjectMocks
    private AccountServiceImpl accountService;

    @Test
    @DisplayName("При открытии счёта несуществующему клиенту выбрасывается исключение")
    void shouldThrowNotFoundExceptionWhenClientDoesNotExist() {
        Long clientId = 1L;
        String accountNumber = "ACC-001";

        Mockito.when(clientRepository.findById(clientId))
                .thenReturn(Optional.empty());

        Assertions.assertThrows(NotFoundException.class,
                () -> accountService.openAccount(clientId, accountNumber));

        Mockito.verify(clientRepository).findById(clientId);
        Mockito.verifyNoInteractions(accountRepository);
    }
}
