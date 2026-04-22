package com.enterprise.wms.repository;

import com.enterprise.wms.domain.entity.ClientEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClientEntityRepository extends JpaRepository<ClientEntity, Long> {
    Optional<ClientEntity> findByClientCode(String clientCode);
}
