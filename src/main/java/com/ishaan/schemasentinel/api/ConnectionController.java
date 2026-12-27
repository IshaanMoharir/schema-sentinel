package com.ishaan.schemasentinel.api;

import com.ishaan.schemasentinel.api.ApiDtos.ConnectionResponse;
import com.ishaan.schemasentinel.api.ApiDtos.CreateConnectionRequest;
import com.ishaan.schemasentinel.persistence.ConnectionProfileEntity;
import com.ishaan.schemasentinel.persistence.ConnectionProfileRepository;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/connections")
public class ConnectionController {

    private final ConnectionProfileRepository repository;

    public ConnectionController(ConnectionProfileRepository repository) {
        this.repository = repository;
    }

    @PostMapping
    public ResponseEntity<ConnectionResponse> create(@Valid @RequestBody CreateConnectionRequest req) {
        if (repository.existsByName(req.name())) {
            throw new IllegalArgumentException("Connection name already exists: " + req.name());
        }

        ConnectionProfileEntity entity = new ConnectionProfileEntity();
        entity.setName(req.name());
        entity.setJdbcUrl(req.jdbcUrl());
        entity.setUsername(req.username());
        entity.setCredentialMode(req.credentialMode());
        entity.setSecretRef(req.secretRef());
        entity.setPgVersionHint(req.pgVersionHint());

        ConnectionProfileEntity saved = repository.save(entity);
        return ResponseEntity
                .created(URI.create("/connections/" + saved.getId()))
                .body(toResponse(saved));
    }

    @GetMapping
    public List<ConnectionResponse> list() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    private ConnectionResponse toResponse(ConnectionProfileEntity e) {
        return new ConnectionResponse(
                e.getId(), e.getName(), e.getJdbcUrl(), e.getUsername(),
                e.getCredentialMode(), e.getPgVersionHint(), e.getCreatedAt()
        );
    }
}