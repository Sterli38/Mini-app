package com.minibank.integration;

import com.minibank.model.Account;
import com.minibank.model.Client;
import com.minibank.repository.AccountRepository;
import com.minibank.repository.ClientRepository;
import com.minibank.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransferIntegrationTest {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private ClientRepository clientRepository;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Account fromAccount;
    private Account toAccount;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        clientRepository.deleteAll();

        Client client = clientRepository.saveAndFlush(
                new Client("Jon", "jon@mail.ru")
        );

        fromAccount = new Account(client, "ACC-001");
        fromAccount.setBalance(BigDecimal.valueOf(5000));

        toAccount = new Account(client, "ACC-002");
        toAccount.setBalance(BigDecimal.valueOf(500));

        fromAccount = accountRepository.saveAndFlush(fromAccount);
        toAccount = accountRepository.saveAndFlush(toAccount);
    }

    @Test
    @DisplayName("Успешный перевод с изменением балансов в БД")
    void shouldTransferMoneySuccessfully() throws Exception {
        String request = createRequest(
                fromAccount.getId(),
                toAccount.getId(),
                BigDecimal.valueOf(300)
        );

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OK"));

        assertThat(getBalance(fromAccount.getId()))
                .isEqualByComparingTo("4700");

        assertThat(getBalance(toAccount.getId()))
                .isEqualByComparingTo("800");

        assertThat(transactionRepository.count()).isEqualTo(2);
    }

    @Test
    @DisplayName("Недостаточно средств для перевода")
    void shouldReturnConflictWhenInsufficientFunds() throws Exception {
        String request = createRequest(
                fromAccount.getId(),
                toAccount.getId(),
                BigDecimal.valueOf(10000)
        );

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isConflict());

        assertThat(getBalance(fromAccount.getId()))
                .isEqualByComparingTo("5000");

        assertThat(getBalance(toAccount.getId()))
                .isEqualByComparingTo("500");

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    @DisplayName("Перевод на несуществующий счёт")
    void shouldReturnNotFoundWhenAccountDoesNotExist() throws Exception {
        String request = createRequest(
                fromAccount.getId(),
                -1L,
                BigDecimal.valueOf(300)
        );

        mockMvc.perform(post("/transfer")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound());

        assertThat(getBalance(fromAccount.getId()))
                .isEqualByComparingTo("5000");

        assertThat(transactionRepository.count()).isZero();
    }

    @Test
    @DisplayName("Откат транзакции при ошибке сохранения второй операции")
    void shouldRollbackTransferWhenSecondTransactionFails()
            throws Exception {

        jdbcTemplate.execute("""
                ALTER TABLE transactions
                ADD CONSTRAINT test_reject_transfer_in
                CHECK (type <> 'TRANSFER_IN')
                """);

        try {
            String request = createRequest(
                    fromAccount.getId(),
                    toAccount.getId(),
                    BigDecimal.valueOf(300)
            );

            mockMvc.perform(post("/transfer")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(request))
                    .andExpect(status().isInternalServerError());

            assertThat(getBalance(fromAccount.getId()))
                    .isEqualByComparingTo("5000");

            assertThat(getBalance(toAccount.getId()))
                    .isEqualByComparingTo("500");

            assertThat(transactionRepository.count()).isZero();

        } finally {
            jdbcTemplate.execute("""
                    ALTER TABLE transactions
                    DROP CONSTRAINT test_reject_transfer_in
                    """);
        }
    }

    private BigDecimal getBalance(Long accountId) {
        return accountRepository.findById(accountId)
                .orElseThrow()
                .getBalance();
    }

    private String createRequest(
            Long fromAccountId,
            Long toAccountId,
            BigDecimal amount
    ) {
        return """
                {
                    "fromAccountId": %d,
                    "toAccountId": %d,
                    "amount": %s
                }
                """.formatted(fromAccountId, toAccountId, amount);
    }
}