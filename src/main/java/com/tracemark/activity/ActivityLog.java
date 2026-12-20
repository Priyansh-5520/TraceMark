package com.tracemark.activity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "activity_log")
public class ActivityLog {
  @Id public UUID id;

  @Column(name = "user_id")
  public UUID userId;

  @Column(nullable = false)
  public String action;

  @Column(name = "resource_type", nullable = false)
  public String resourceType;

  @Column(name = "resource_id")
  public UUID resourceId;

  @Column(nullable = false)
  public String description;

  @Column(name = "occurred_at", nullable = false)
  public Instant occurredAt;

  public ActivityLog() {}
}
