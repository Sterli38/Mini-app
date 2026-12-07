package com.minibank.repository;

import com.minibank.model.Client;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ClientRepository extends JpaRepository<Client, Long> {
    boolean existsByEmail(String email);

    /** Клиенты вместе со счетами одним запросом (решение N+1 из модуля 6). */
    @Query("select distinct c from Client c left join fetch c.accounts")
    List<Client> findAllWithAccounts();
}
