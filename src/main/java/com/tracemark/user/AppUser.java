package com.tracemark.user;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_user")
public class AppUser {
  @Id public UUID id;

  @Column(name = "google_id", nullable = false, unique = true)
  public String googleId;

  @Column(nullable = false)
  public String name;

  @Column(nullable = false, unique = true)
  public String email;

  @Column(name = "profile_picture")
  public String profilePicture;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  public Role role;

  @Enumerated(EnumType.STRING)
  @Column(name = "account_status", nullable = false)
  public AccountStatus accountStatus;

  @Column(name = "created_at", nullable = false)
  public Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  public Instant updatedAt;

  @Column(name = "last_login_at")
  public Instant lastLoginAt;

  public AppUser() {}

  public enum Role {
    ADMIN,
    USER
  }

  public enum AccountStatus {
    ACTIVE,
    INACTIVE
  }
}
