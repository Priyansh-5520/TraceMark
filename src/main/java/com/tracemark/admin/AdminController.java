package com.tracemark.admin;

import com.tracemark.activity.*;
import com.tracemark.user.*;
import com.tracemark.vault.*;
import java.time.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private final UserRepository users;
  private final ActivityRepository activities;
  private final DocumentRepository docs;
  private final CopyRepository copies;

  public AdminController(
      UserRepository u, ActivityRepository a, DocumentRepository d, CopyRepository c) {
    users = u;
    activities = a;
    docs = d;
    copies = c;
  }

  private Map<String, Object> user(AppUser u) {
    return Map.of(
        "id",
        u.id,
        "name",
        u.name,
        "email",
        u.email,
        "profilePicture",
        u.profilePicture == null ? "" : u.profilePicture,
        "role",
        u.role,
        "accountStatus",
        u.accountStatus,
        "createdAt",
        u.createdAt,
        "lastLoginAt",
        u.lastLoginAt == null ? "" : u.lastLoginAt);
  }

  @GetMapping("/users")
  public Page<Map<String, Object>> list(
      @RequestParam(defaultValue = "") String search,
      @RequestParam(required = false) AppUser.AccountStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    var p =
        users.findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
            search,
            search,
            PageRequest.of(
                Math.max(page, 0),
                Math.min(100, Math.max(size, 1)),
                Sort.by(Sort.Direction.DESC, "createdAt")));
    if (status == null) return p.map(this::user);
    var filtered =
        p.getContent().stream().filter(u -> u.accountStatus == status).map(this::user).toList();
    return new PageImpl<>(filtered, p.getPageable(), filtered.size());
  }

  @GetMapping("/users/{id}")
  public Map<String, Object> detail(@PathVariable UUID id) {
    return users
        .findById(id)
        .map(this::user)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  public record Status(@jakarta.validation.constraints.NotNull AppUser.AccountStatus status) {}

  @PatchMapping("/users/{id}/status")
  public Map<String, Object> status(
      @PathVariable UUID id, @RequestBody @jakarta.validation.Valid Status r) {
    AppUser u =
        users.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    u.accountStatus = r.status();
    u.updatedAt = Instant.now();
    return user(users.save(u));
  }

  @GetMapping("/activities")
  public Page<ActivityLog> activities(
      @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
    return activities.findAll(
        PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(size, 1)),
            Sort.by(Sort.Direction.DESC, "occurredAt")));
  }

  @GetMapping("/statistics")
  public Map<String, Object> stats() {
    return Map.of(
        "totalUsers",
        users.count(),
        "activeUsers",
        users.countByAccountStatus(AppUser.AccountStatus.ACTIVE),
        "inactiveUsers",
        users.countByAccountStatus(AppUser.AccountStatus.INACTIVE),
        "totalDocuments",
        docs.count(),
        "totalCopies",
        copies.count());
  }
}
