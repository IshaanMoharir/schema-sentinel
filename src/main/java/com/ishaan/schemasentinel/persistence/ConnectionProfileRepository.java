package com.ishaan.schemasentinel.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConnectionProfileRepository extends JpaRepository<ConnectionProfileEntity, UUID> {

    boolean existsByName(String name);
}