package com.ishaan.schemasentinel.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "connection_profiles")
public class ConnectionProfileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String jdbcUrl;

    @Column(nullable = false)
    private String username;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CredentialMode credentialMode;

    // Env var name (when ENV) or encrypted ciphertext ref (when ENCRYPTED)
    @Column(nullable = false)
    private String secretRef;

    private String pgVersionHint;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public enum CredentialMode {
        ENV,
        ENCRYPTED
    }

    // getters & setters
    public UUID getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getJdbcUrl() { return jdbcUrl; }
    public void setJdbcUrl(String jdbcUrl) { this.jdbcUrl = jdbcUrl; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public CredentialMode getCredentialMode() { return credentialMode; }
    public void setCredentialMode(CredentialMode credentialMode) { this.credentialMode = credentialMode; }
    public String getSecretRef() { return secretRef; }
    public void setSecretRef(String secretRef) { this.secretRef = secretRef; }
    public String getPgVersionHint() { return pgVersionHint; }
    public void setPgVersionHint(String pgVersionHint) { this.pgVersionHint = pgVersionHint; }
    public Instant getCreatedAt() { return createdAt; }
}