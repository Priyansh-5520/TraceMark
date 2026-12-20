package com.tracemark.user;

import com.tracemark.auth.AuthController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
public class UserController {
  private final UserRepository users;

  public UserController(UserRepository u) {
    users = u;
  }

  private AppUser current(Jwt j) {
    return users
        .findById(UUID.fromString(j.getSubject()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  }

  @GetMapping("/me")
  public Map<String, Object> me(@AuthenticationPrincipal Jwt j) {
    return AuthController.profile(current(j));
  }

  public record Update(@NotBlank @Size(max = 200) String name) {}

  @PutMapping("/me")
  public Map<String, Object> update(@AuthenticationPrincipal Jwt j, @RequestBody @Valid Update r) {
    AppUser u = current(j);
    u.name = r.name().trim();
    u.updatedAt = Instant.now();
    users.save(u);
    return AuthController.profile(u);
  }
}
