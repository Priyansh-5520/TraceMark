package com.tracemark.user;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<AppUser, UUID> {
  Optional<AppUser> findByGoogleId(String id);

  Optional<AppUser> findByEmailIgnoreCase(String email);

  Page<AppUser> findByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
      String name, String email, Pageable pageable);

  long countByAccountStatus(AppUser.AccountStatus status);
}
