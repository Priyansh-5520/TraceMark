package com.tracemark.dashboard;

import com.tracemark.activity.*;
import com.tracemark.user.*;
import com.tracemark.vault.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
  private final DocumentRepository docs;
  private final CopyRepository copies;
  private final UserRepository users;
  private final ActivityRepository activity;

  public DashboardController(
      DocumentRepository d, CopyRepository c, UserRepository u, ActivityRepository a) {
    docs = d;
    copies = c;
    users = u;
    activity = a;
  }

  @GetMapping("/user")
  public Map<String, Object> user(@AuthenticationPrincipal Jwt j) {
    UUID id = UUID.fromString(j.getSubject());
    return Map.of(
        "totalDocuments",
        docs.countByOwnerId(id),
        "totalCopies",
        copies.countByOwnerId(id),
        "recentDocuments",
        docs.findByOwnerIdAndOriginalFilenameContainingIgnoreCase(
                id, "", PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "uploadedAt")))
            .map(
                d -> Map.of("id", d.id, "filename", d.originalFilename, "uploadedAt", d.uploadedAt))
            .getContent(),
        "recentActivities",
        activity
            .findByUserId(id, PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "occurredAt")))
            .getContent()
            .stream()
            .map(
                a ->
                    Map.of(
                        "action",
                        a.action,
                        "description",
                        a.description,
                        "timestamp",
                        a.occurredAt))
            .toList());
  }

  @GetMapping("/admin")
  public Map<String, Object> admin() {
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
