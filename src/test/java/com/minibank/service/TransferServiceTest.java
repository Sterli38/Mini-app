package com.minibank.service;

import com.minibank.config.MiniBankProperties;
import com.minibank.exception.InsufficientFundsException;
import com.minibank.exception.NotFoundException;
import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.model.Transaction;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

@ExtendWith({MockitoExtension.class, OutputCaptureExtension.class})
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private TransactionRepository transactionRepository;

    @Captor
    private ArgumentCaptor<Transaction> transactionCaptor;

    private TransferServiceImpl transferService;

    private Account fromAccount;
    private Account toAccount;

    private static final Long FROM_ACCOUNT_ID = 1L;
    private static final Long TO_ACCOUNT_ID = 2L;
    private static final BigDecimal THRESHOLD = BigDecimal.valueOf(1000);

    @BeforeEach
    void setUp() {
        MiniBankProperties properties = new MiniBankProperties(THRESHOLD);

        transferService = new TransferServiceImpl(
                accountRepository,
                transactionRepository,
                properties, mock(org.springframework.context.ApplicationEventPublisher.class)
        );

        Client client = new Client("Jon", "jon@mail.ru");

        fromAccount = new Account(client, "ACC-001");
        toAccount = new Account(client, "ACC-002");

        fromAccount.setBalance(BigDecimal.valueOf(5000));
        toAccount.setBalance(BigDecimal.valueOf(500));
    }

    @Test
    @DisplayName("Успешный перевод денежных средств между счетами")
    void shouldTransferMoneySuccessfully() {
        BigDecimal amount = BigDecimal.valueOf(300);

        mockExistingAccounts();

        transferService.transfer(
                FROM_ACCOUNT_ID,
                TO_ACCOUNT_ID,
                amount
        );

        assertThat(fromAccount.getBalance())
                .isEqualByComparingTo("4700");

        assertThat(toAccount.getBalance())
                .isEqualByComparingTo("800");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);
        verify(accountRepository).findById(TO_ACCOUNT_ID);

        verify(transactionRepository, times(2))
                .save(transactionCaptor.capture());

        List<Transaction> transactions = transactionCaptor.getAllValues();

        assertThat(transactions).hasSize(2);

        Transaction outgoing = transactions.stream()
                .filter(t -> "TRANSFER_OUT".equals(t.getType()))
                .findFirst()
                .orElseThrow();

        Transaction incoming = transactions.stream()
                .filter(t -> "TRANSFER_IN".equals(t.getType()))
                .findFirst()
                .orElseThrow();

        assertThat(outgoing.getAccount()).isSameAs(fromAccount);
        assertThat(outgoing.getAmount()).isEqualByComparingTo("-300");
        assertThat(outgoing.getType()).isEqualTo("TRANSFER_OUT");

        assertThat(incoming.getAccount()).isSameAs(toAccount);
        assertThat(incoming.getAmount()).isEqualByComparingTo("300");
        assertThat(incoming.getType()).isEqualTo("TRANSFER_IN");

        verifyNoMoreInteractions(
                accountRepository,
                transactionRepository
        );
    }

    @Test
    @DisplayName("Перевод при недостаточном количестве средств")
    void shouldThrowExceptionWhenInsufficientFunds() {
        BigDecimal amount = BigDecimal.valueOf(300);

        fromAccount.setBalance(BigDecimal.valueOf(100));

        mockExistingAccounts();

        InsufficientFundsException exception = assertThrows(
                InsufficientFundsException.class,
                () -> transferService.transfer(
                        FROM_ACCOUNT_ID,
                        TO_ACCOUNT_ID,
                        amount
                )
        );

        assertThat(exception.getMessage())
                .isEqualTo("Insufficient funds on account 1");

        assertThat(fromAccount.getBalance())
                .isEqualByComparingTo("100");

        assertThat(toAccount.getBalance())
                .isEqualByComparingTo("500");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);
        verify(accountRepository).findById(TO_ACCOUNT_ID);

        verifyNoInteractions(transactionRepository);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    @DisplayName("Перевод с несуществующего счёта отправителя")
    void shouldThrowExceptionWhenFromAccountNotFound() {
        BigDecimal amount = BigDecimal.valueOf(300);

        when(accountRepository.findById(FROM_ACCOUNT_ID))
                .thenReturn(Optional.empty());

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> transferService.transfer(
                        FROM_ACCOUNT_ID,
                        TO_ACCOUNT_ID,
                        amount
                )
        );

        assertThat(exception.getMessage())
                .isEqualTo("Account not found: 1");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);

        verify(accountRepository, never())
                .findById(TO_ACCOUNT_ID);

        verifyNoInteractions(transactionRepository);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    @DisplayName("Перевод на несуществующий счёт получателя")
    void shouldThrowExceptionWhenToAccountNotFound() {
        BigDecimal amount = BigDecimal.valueOf(300);

        when(accountRepository.findById(FROM_ACCOUNT_ID))
                .thenReturn(Optional.of(fromAccount));

        when(accountRepository.findById(TO_ACCOUNT_ID))
                .thenReturn(Optional.empty());

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> transferService.transfer(
                        FROM_ACCOUNT_ID,
                        TO_ACCOUNT_ID,
                        amount
                )
        );

        assertThat(exception.getMessage())
                .isEqualTo("Account not found: 2");

        assertThat(fromAccount.getBalance())
                .isEqualByComparingTo("5000");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);
        verify(accountRepository).findById(TO_ACCOUNT_ID);

        verifyNoInteractions(transactionRepository);
        verifyNoMoreInteractions(accountRepository);
    }

    @Test
    @DisplayName("Перевод выше порога крупного перевода")
    void shouldLogLargeTransferWhenAmountExceedsThreshold(
            CapturedOutput output
    ) {
        BigDecimal amount = BigDecimal.valueOf(2000);

        mockExistingAccounts();

        transferService.transfer(
                FROM_ACCOUNT_ID,
                TO_ACCOUNT_ID,
                amount
        );

        assertThat(fromAccount.getBalance())
                .isEqualByComparingTo("3000");

        assertThat(toAccount.getBalance())
                .isEqualByComparingTo("2500");

        assertThat(output.getAll())
                .contains("Large transfer detected")
                .contains("Amount=2000")
                .contains("threshold=1000");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);
        verify(accountRepository).findById(TO_ACCOUNT_ID);

        verify(transactionRepository, times(2))
                .save(any(Transaction.class));

        verifyNoMoreInteractions(
                accountRepository,
                transactionRepository
        );
    }

    @Test
    @DisplayName("Перевод суммы, равной порогу крупного перевода")
    void shouldLogLargeTransferWhenAmountEqualsThreshold(
            CapturedOutput output
    ) {
        BigDecimal amount = BigDecimal.valueOf(1000);

        mockExistingAccounts();

        transferService.transfer(
                FROM_ACCOUNT_ID,
                TO_ACCOUNT_ID,
                amount
        );

        assertThat(fromAccount.getBalance())
                .isEqualByComparingTo("4000");

        assertThat(toAccount.getBalance())
                .isEqualByComparingTo("1500");

        assertThat(output.getAll())
                .contains("Large transfer detected")
                .contains("Amount=1000")
                .contains("threshold=1000");

        verify(accountRepository).findById(FROM_ACCOUNT_ID);
        verify(accountRepository).findById(TO_ACCOUNT_ID);

        verify(transactionRepository, times(2))
                .save(any(Transaction.class));

        verifyNoMoreInteractions(
                accountRepository,
                transactionRepository
        );
    }

    private void mockExistingAccounts() {
        when(accountRepository.findById(FROM_ACCOUNT_ID))
                .thenReturn(Optional.of(fromAccount));

        when(accountRepository.findById(TO_ACCOUNT_ID))
                .thenReturn(Optional.of(toAccount));
    }
}
