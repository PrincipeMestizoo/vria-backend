package com.vria.transfer.repository;

import com.vria.transfer.model.Transfer;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TransferRepository extends JpaRepository<Transfer, Long> {

    @Override
    @EntityGraph(attributePaths = {"registeredBy", "receipt"})
    List<Transfer> findAll();

    Optional<Transfer> findByRegisteredByIdUserAndIdempotencyKey(Long idUser, String idempotencyKey);

    boolean existsByReferenceKeyAndBankKeyAndAmount(String referenceKey, String bankKey, BigDecimal amount);
}
