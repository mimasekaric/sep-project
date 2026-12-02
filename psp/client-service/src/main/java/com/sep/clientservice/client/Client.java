package com.sep.clientservice.client;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * A PSP client - a system that integrates with the PSP (e.g. the online parking system).
 */
@Entity
@Table(name = "client")
@Getter
@Setter
@NoArgsConstructor
public class Client {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    /** Hash of the API key; the key itself is shown to the client only once. */
    @Column(nullable = false)
    private String apiKeyHash;

    /** Encrypted secret used to sign status webhooks (HMAC). */
    @Column(nullable = false, length = 512)
    private String hmacSecretEnc;

    @Column(nullable = false, length = 500)
    private String webhookUrl;

    @Column(nullable = false, length = 500)
    private String successUrl;

    @Column(nullable = false, length = 500)
    private String failedUrl;

    @Column(nullable = false, length = 500)
    private String errorUrl;
}
