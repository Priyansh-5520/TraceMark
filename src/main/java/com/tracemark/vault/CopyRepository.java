package com.tracemark.vault;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CopyRepository extends JpaRepository<DocumentCopy, UUID> {
  List<DocumentCopy> findByDocumentIdAndOwnerIdOrderByCopyNumber(UUID document, UUID owner);

  Optional<DocumentCopy> findTopByDocumentIdAndOwnerIdOrderByCopyNumberDesc(
      UUID document, UUID owner);

  Optional<DocumentCopy> findByIdAndOwnerId(UUID id, UUID owner);

  long countByOwnerId(UUID owner);

  void deleteByDocumentId(UUID id);
}
