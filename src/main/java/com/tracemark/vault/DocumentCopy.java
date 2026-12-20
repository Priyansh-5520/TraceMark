package com.tracemark.vault;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
    name = "document_copy",
    uniqueConstraints = @UniqueConstraint(columnNames = {"document_id", "copy_number"}))
public class DocumentCopy {
  @Id public UUID id;

  @Column(name = "document_id", nullable = false)
  public UUID documentId;

  @Column(name = "owner_id", nullable = false)
  public UUID ownerId;

  @Column(name = "copy_number", nullable = false)
  public int copyNumber;

  @Column(name = "original_filename", nullable = false)
  public String originalFilename;

  @Column(name = "storage_filename", nullable = false)
  public String storageFilename;

  @Column(name = "file_type", nullable = false)
  public String fileType;

  @Column(name = "file_size", nullable = false)
  public long fileSize;

  @Column(name = "sha256_hash", nullable = false)
  public String sha256Hash;

  @Column(name = "storage_path", nullable = false)
  public String storagePath;

  @Column(nullable = false)
  public String status;

  @Column(name = "created_at", nullable = false)
  public Instant createdAt;

  protected DocumentCopy() {}
}
