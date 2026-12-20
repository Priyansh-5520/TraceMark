package com.tracemark.fingerprint;

import java.util.UUID;

public record SearchResult(Status status, UUID matchedCopyId, Integer copyNumber) {
  public enum Status {
    MATCH_FOUND,
    NO_MATCH_FOUND,
    NOT_IMPLEMENTED
  }
}
