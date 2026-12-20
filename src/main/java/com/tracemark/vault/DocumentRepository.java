package com.tracemark.vault;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentRepository extends JpaRepository<VaultDocument, UUID> {
  Page<VaultDocument> findByOwnerIdAndOriginalFilenameContainingIgnoreCase(
      UUID owner, String filename, Pageable page);

  Optional<VaultDocument> findByIdAndOwnerId(UUID id, UUID owner);

  long countByOwnerId(UUID owner);
}
