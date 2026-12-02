package com.sep.clientservice.merchant;

import com.sep.clientservice.client.Client;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A merchant of a client. A client can serve one or more merchants.
 */
@Entity
@Table(name = "merchant")
@Getter
@Setter
@NoArgsConstructor
public class Merchant {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id")
    private Client client;

    /** MERCHANT_ID from the specification (Table 1). */
    @Column(nullable = false, unique = true)
    private String merchantId;

    @Column(nullable = false)
    private String name;
}
