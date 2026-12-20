package com.tracemark.activity;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/activities")
public class ActivityController {
  private final ActivityRepository repo;

  public ActivityController(ActivityRepository r) {
    repo = r;
  }

  @GetMapping("/me")
  public Page<ActivityLog> me(
      @AuthenticationPrincipal Jwt j,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return repo.findByUserId(
        UUID.fromString(j.getSubject()),
        PageRequest.of(
            Math.max(0, page),
            Math.min(100, Math.max(1, size)),
            Sort.by(Sort.Direction.DESC, "occurredAt")));
  }
}
