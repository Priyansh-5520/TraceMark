package com.tracemark.auth;

import com.google.api.client.googleapis.auth.oauth2.*;
import com.tracemark.activity.*;
import com.tracemark.user.*;
import jakarta.validation.constraints.NotBlank;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  public record GoogleRequest(@NotBlank String credential) {}

  public record Session(
      String accessToken, String tokenType, Instant expiresAt, Map<String, Object> user) {}

  private final UserRepository users;
  private final ActivityRepository activities;
  private final JwtEncoder encoder;
  private final String clientId;
  private final Set<String> admins;
  private final Duration ttl;

  public AuthController(
      UserRepository u,
      ActivityRepository a,
      JwtEncoder e,
      @Value("${tracemark.google-client-id}") String cid,
      @Value("${tracemark.admin-emails}") String adminEmails,
      @Value("${tracemark.jwt-ttl}") Duration ttl) {
    users = u;
    activities = a;
    encoder = e;
    clientId = cid;
    this.ttl = ttl;
    admins = new HashSet<>();
    for (String x : adminEmails.split(",")) if (!x.isBlank()) admins.add(x.trim().toLowerCase());
  }

  @PostMapping("/google")
  public Session google(@RequestBody @jakarta.validation.Valid GoogleRequest request) {
    try {
      if (clientId.isBlank()) throw new IllegalStateException();
      GoogleIdToken idToken =
          new GoogleIdTokenVerifier.Builder(
                  new com.google.api.client.http.javanet.NetHttpTransport(),
                  com.google.api.client.json.jackson2.JacksonFactory.getDefaultInstance())
              .setAudience(List.of(clientId))
              .build()
              .verify(request.credential());
      if (idToken == null)
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Google credential");
      var p = idToken.getPayload();
      if (!Boolean.TRUE.equals(p.get("email_verified")))
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google email is not verified");
      String email = p.getEmail().toLowerCase(Locale.ROOT);
      Instant now = Instant.now();
      AppUser u =
          users
              .findByGoogleId(p.getSubject())
              .orElseGet(
                  () -> {
                    AppUser n = new AppUser();
                    n.id = UUID.randomUUID();
                    n.googleId = p.getSubject();
                    n.createdAt = now;
                    n.role = admins.contains(email) ? AppUser.Role.ADMIN : AppUser.Role.USER;
                    n.accountStatus = AppUser.AccountStatus.ACTIVE;
                    return n;
                  });
      if (u.accountStatus != AppUser.AccountStatus.ACTIVE)
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account inactive");
      boolean first = u.lastLoginAt == null;
      u.name = String.valueOf(p.get("name"));
      u.email = email;
      u.profilePicture = (String) p.get("picture");
      u.lastLoginAt = now;
      u.updatedAt = now;
      users.save(u);
      ActivityLog log = new ActivityLog();
      log.id = UUID.randomUUID();
      log.userId = u.id;
      log.action = first ? "REGISTER" : "LOGIN";
      log.resourceType = "USER";
      log.resourceId = u.id;
      log.description = first ? "User registered" : "User logged in";
      log.occurredAt = now;
      activities.save(log);
      Instant exp = now.plus(ttl);
      JwtClaimsSet claims =
          JwtClaimsSet.builder()
              .issuer("tracemark")
              .subject(u.id.toString())
              .issuedAt(now)
              .expiresAt(exp)
              .claim("role", "ROLE_" + u.role.name())
              .claim("email", u.email)
              .build();
      String token =
          encoder
              .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
              .getTokenValue();
      return new Session(token, "Bearer", exp, profile(u));
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Google authentication failed");
    }
  }

  @GetMapping("/me")
  public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
    return profile(user(jwt));
  }

  @PostMapping("/logout")
  public ResponseEntity<Void> logout() {
    return ResponseEntity.noContent().build();
  }

  AppUser user(Jwt jwt) {
    return users
        .findById(UUID.fromString(jwt.getSubject()))
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
  }

  public static Map<String, Object> profile(AppUser u) {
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
        u.accountStatus);
  }
}
