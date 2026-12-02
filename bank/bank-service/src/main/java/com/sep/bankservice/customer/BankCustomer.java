package com.sep.bankservice.customer;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A customer of the bank (buyers and the merchant all bank here - spec note).
 */
@Entity
@Table(name = "bank_customer")
@Getter
@Setter
@NoArgsConstructor
public class BankCustomer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Login for the mobile banking app. */
    @Column(nullable = false, unique = true)
    private String username;

    @Column(nullable = false)
    private String passwordHash;
}
