package com.vria.receipt.repository;

import com.vria.receipt.model.Receipt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    Optional<Receipt> findByUploadedByIdUserAndContentHash(Long idUser, String contentHash);
}
