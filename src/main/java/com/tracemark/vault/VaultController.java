package com.tracemark.vault;

import com.tracemark.activity.*;
import com.tracemark.user.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/vault")
@Validated
public class VaultController {
  private final DocumentRepository docs;
  private final CopyRepository copies;
  private final UserRepository users;
  private final ActivityRepository activities;
  private final FileStorageService storage;
  private final int maxCopies;

  public VaultController(
      DocumentRepository d,
      CopyRepository c,
      UserRepository u,
      ActivityRepository a,
      FileStorageService s,
      @Value("${tracemark.max-copies}") int m) {
    docs = d;
    copies = c;
    users = u;
    activities = a;
    storage = s;
    maxCopies = m;
  }

  private UUID owner(Jwt j) {
    return UUID.fromString(j.getSubject());
  }

  private VaultDocument doc(UUID id, UUID uid) {
    return docs.findByIdAndOwnerId(id, uid)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  private void log(UUID uid, String action, String type, UUID id, String desc) {
    ActivityLog a = new ActivityLog();
    a.id = UUID.randomUUID();
    a.userId = uid;
    a.action = action;
    a.resourceType = type;
    a.resourceId = id;
    a.description = desc;
    a.occurredAt = Instant.now();
    activities.save(a);
  }

  private Map<String, Object> view(VaultDocument d) {
    return Map.of(
        "id",
        d.id,
        "filename",
        d.originalFilename,
        "fileType",
        d.fileType,
        "mimeType",
        d.mimeType,
        "size",
        d.fileSize,
        "totalCopies",
        d.totalCopies,
        "uploadedAt",
        d.uploadedAt,
        "status",
        d.status);
  }

  @PostMapping(value = "/documents", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  @Transactional
  public Map<String, Object> upload(
      @AuthenticationPrincipal Jwt jwt,
      @RequestPart("file") MultipartFile file,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100) int numberOfCopies) {
    if (numberOfCopies > maxCopies)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Copy limit exceeded");
    UUID uid = owner(jwt);
    List<String> made = new ArrayList<>();
    try {
      var f = storage.save(file);
      made.add(f.path());
      VaultDocument d = new VaultDocument();
      d.id = UUID.randomUUID();
      d.ownerId = uid;
      d.originalFilename = FileStorageService.cleanName(file.getOriginalFilename());
      d.storageFilename = f.name();
      d.fileType = f.type();
      d.mimeType = f.mime();
      d.fileSize = f.size();
      d.sha256Hash = f.hash();
      d.storagePath = f.path();
      d.status = "ACTIVE";
      d.uploadedAt = Instant.now();
      d.updatedAt = d.uploadedAt;
      d.totalCopies = 0;
      docs.save(d);
      generate(d, numberOfCopies, made);
      log(uid, "UPLOAD", "DOCUMENT", d.id, "Uploaded a document");
      return view(d);
    } catch (Exception e) {
      made.forEach(storage::delete);
      throw e;
    }
  }

  private void generate(VaultDocument d, int n, List<String> made) throws java.io.IOException {
    int next =
        copies
            .findTopByDocumentIdAndOwnerIdOrderByCopyNumberDesc(d.id, d.ownerId)
            .map(c -> c.copyNumber + 1)
            .orElse(1);
    for (int i = next; i < next + n; i++) {
      var f = storage.copy(storage.resolve(d.storagePath), d.fileType, d.mimeType);
      made.add(f.path());
      DocumentCopy c = new DocumentCopy();
      c.id = UUID.randomUUID();
      c.documentId = d.id;
      c.ownerId = d.ownerId;
      c.copyNumber = i;
      c.originalFilename = d.originalFilename;
      c.storageFilename = f.name();
      c.fileType = d.fileType;
      c.fileSize = f.size();
      c.sha256Hash = f.hash();
      c.storagePath = f.path();
      c.status = "ACTIVE";
      c.createdAt = Instant.now();
      copies.save(c);
      d.totalCopies++;
    }
    d.updatedAt = Instant.now();
    docs.save(d);
    if (n > 0)
      log(d.ownerId, "COPY_GENERATE", "DOCUMENT", d.id, "Generated " + n + " independent copies");
  }

  @GetMapping("/documents")
  public Page<Map<String, Object>> list(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam(defaultValue = "") String search,
      @RequestParam(defaultValue = "") String type,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    if (page < 0 || size < 1 || size > 100)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
    var p =
        docs.findByOwnerIdAndOriginalFilenameContainingIgnoreCase(
            owner(jwt),
            search,
            PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "uploadedAt")));
    if (type.isBlank()) return p.map(this::view);
    var matches =
        p.getContent().stream()
            .filter(d -> type.equalsIgnoreCase(d.fileType))
            .map(this::view)
            .toList();
    return new PageImpl<>(matches, p.getPageable(), matches.size());
  }

  @GetMapping("/documents/{id}")
  public Map<String, Object> details(@AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    var d = doc(id, owner(j));
    var result = new LinkedHashMap<>(view(d));
    result.put(
        "copies",
        copies.findByDocumentIdAndOwnerIdOrderByCopyNumber(id, owner(j)).stream()
            .map(this::copyView)
            .toList());
    return result;
  }

  private Map<String, Object> copyView(DocumentCopy c) {
    return Map.of(
        "id",
        c.id,
        "copyNumber",
        c.copyNumber,
        "filename",
        c.originalFilename,
        "fileType",
        c.fileType,
        "size",
        c.fileSize,
        "createdAt",
        c.createdAt,
        "status",
        c.status);
  }

  @PostMapping("/documents/{id}/copies")
  @Transactional
  public Map<String, Object> addCopies(
      @AuthenticationPrincipal Jwt j, @PathVariable UUID id, @RequestBody @Valid Count req) {
    if (req.numberOfCopies() > maxCopies)
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Copy limit exceeded");
    VaultDocument d = doc(id, owner(j));
    List<String> made = new ArrayList<>();
    try {
      generate(d, req.numberOfCopies(), made);
      return view(d);
    } catch (Exception e) {
      made.forEach(storage::delete);
      throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Copy generation failed");
    }
  }

  public record Count(@Min(1) int numberOfCopies) {}

  @GetMapping("/documents/{id}/copies")
  public List<Map<String, Object>> listCopies(
      @AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    doc(id, owner(j));
    return copies.findByDocumentIdAndOwnerIdOrderByCopyNumber(id, owner(j)).stream()
        .map(this::copyView)
        .toList();
  }

  @GetMapping("/copies/{id}")
  public Map<String, Object> copyDetails(@AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    return copies
        .findByIdAndOwnerId(id, owner(j))
        .map(this::copyView)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  @GetMapping("/documents/{id}/download")
  public ResponseEntity<org.springframework.core.io.Resource> download(
      @AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    var d = doc(id, owner(j));
    log(owner(j), "FILE_DOWNLOAD", "DOCUMENT", id, "Downloaded original document");
    return file(d.storagePath, d.originalFilename, d.mimeType);
  }

  @GetMapping("/copies/{id}/download")
  public ResponseEntity<org.springframework.core.io.Resource> downloadCopy(
      @AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    var c =
        copies
            .findByIdAndOwnerId(id, owner(j))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    var d = doc(c.documentId, owner(j));
    log(owner(j), "COPY_DOWNLOAD", "COPY", id, "Downloaded generated copy");
    return file(c.storagePath, c.originalFilename, d.mimeType);
  }

  private ResponseEntity<org.springframework.core.io.Resource> file(
      String path, String name, String type) {
    try {
      return ResponseEntity.ok()
          .contentType(
              MediaType.parseMediaType(type.contains("/") ? type : "application/octet-stream"))
          .header(
              HttpHeaders.CONTENT_DISPOSITION,
              ContentDisposition.attachment().filename(name).build().toString())
          .body(new org.springframework.core.io.FileSystemResource(storage.resolve(path)));
    } catch (Exception e) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }
  }

  @DeleteMapping("/copies/{id}")
  @Transactional
  public ResponseEntity<Void> deleteCopy(@AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    UUID uid = owner(j);
    var c =
        copies
            .findByIdAndOwnerId(id, uid)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    storage.delete(c.storagePath);
    copies.delete(c);
    VaultDocument d = doc(c.documentId, uid);
    d.totalCopies = Math.max(0, d.totalCopies - 1);
    docs.save(d);
    log(uid, "COPY_DELETE", "COPY", id, "Deleted a generated copy");
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/documents/{id}")
  @Transactional
  public ResponseEntity<Void> deleteDoc(@AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    UUID uid = owner(j);
    var d = doc(id, uid);
    copies
        .findByDocumentIdAndOwnerIdOrderByCopyNumber(id, uid)
        .forEach(c -> storage.delete(c.storagePath));
    storage.delete(d.storagePath);
    docs.delete(d);
    log(uid, "FILE_DELETE", "DOCUMENT", id, "Deleted a document and its copies");
    return ResponseEntity.noContent().build();
  }

  @PostMapping("/documents/{id}/fingerprint-search")
  public ResponseEntity<Map<String, String>> fingerprint(
      @AuthenticationPrincipal Jwt j, @PathVariable UUID id) {
    doc(id, owner(j));
    return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED)
        .body(
            Map.of(
                "status",
                "NOT_IMPLEMENTED",
                "message",
                "Fingerprint analysis is planned for a later phase"));
  }
}
