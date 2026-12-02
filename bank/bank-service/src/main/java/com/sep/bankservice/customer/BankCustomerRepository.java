package com.sep.bankservice.customer;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface BankCustomerRepository extends JpaRepository<BankCustomer, Long> {

    Optional<BankCustomer> findByUsername(String username);
}
