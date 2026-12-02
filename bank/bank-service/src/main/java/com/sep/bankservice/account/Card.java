package com.sep.bankservice.account;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A payment card issued for an account.
 */
@Entity
@Table(name = "card")
@Getter
@Setter
@NoArgsConstructor
public class Card {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id")
    private Account account;

    /** Keyed hash (HMAC) of the full PAN - the PAN itself is never stored (PCI DSS 3). */
    @Column(nullable = false, unique = true)
    private String panHash;

    @Column(nullable = false)
    private String holderName;

    /** MM/YY */
    @Column(nullable = false, length = 5)
    private String expiryDate;

    @Column(nullable = false)
    private String cvvHash;
}
