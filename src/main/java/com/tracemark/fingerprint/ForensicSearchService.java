package com.tracemark.fingerprint;

import java.util.UUID;

/**
 * Future extension boundary. Implementations must authenticate an extracted fingerprint before
 * matching a copy.
 */
public interface ForensicSearchService {
  SearchResult search(UUID ownerId, UUID documentId, byte[] suspectedFile);
}
