package com.tracemark.vault;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vault_document")
public class VaultDocument {
  @Id public UUID id;

  @Column(name = "owner_id", nullable = false)
  public UUID ownerId;

  @Column(name = "original_filename", nullable = false)
  public String originalFilename;

  @Column(name = "storage_filename", nullable = false)
  public String storageFilename;

  @Column(name = "file_type", nullable = false)
  public String fileType;

  @Column(name = "mime_type", nullable = false)
  public String mimeType;

  @Column(name = "file_size", nullable = false)
  public long fileSize;

  @Column(name = "sha256_hash", nullable = false)
  public String sha256Hash;

  @Column(name = "storage_path", nullable = false)
  public String storagePath;

  @Column(name = "total_copies", nullable = false)
  public int totalCopies;

  @Column(nullable = false)
  public String status;

  @Column(name = "uploaded_at", nullable = false)
  public Instant uploadedAt;

  @Column(name = "updated_at", nullable = false)
  public Instant updatedAt;

  protected VaultDocument() {}
}
