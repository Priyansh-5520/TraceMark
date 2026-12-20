package com.tracemark.activity;

import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ActivityRepository extends JpaRepository<ActivityLog, UUID> {
  Page<ActivityLog> findByUserId(UUID userId, Pageable pageable);
}
