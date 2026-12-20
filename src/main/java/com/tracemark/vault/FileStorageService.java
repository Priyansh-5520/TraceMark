package com.tracemark.vault;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileStorageService {
  private final Path root;

  public FileStorageService(@Value("${tracemark.storage-root}") String root) throws IOException {
    this.root = Path.of(root).toAbsolutePath().normalize();
    Files.createDirectories(this.root);
  }

  public record Stored(
      String name, String path, long size, String hash, String type, String mime) {}

  public Stored save(MultipartFile f) throws IOException {
    String original = cleanName(f.getOriginalFilename());
    String ext = extension(original);
    Map<String, String> allowed =
        Map.of(
            "pdf",
            "application/pdf",
            "doc",
            "application/msword",
            "docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "txt",
            "text/plain",
            "jpg",
            "image/jpeg",
            "jpeg",
            "image/jpeg",
            "png",
            "image/png",
            "webp",
            "image/webp");
    String expected = allowed.get(ext);
    if (expected == null)
      throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported file type");
    byte[] bytes = f.getBytes();
    if (bytes.length == 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty file");
    String actual = f.getContentType() == null ? "" : f.getContentType();
    if (!matches(bytes, ext))
      throw new ResponseStatusException(
          HttpStatus.UNSUPPORTED_MEDIA_TYPE, "File content does not match its extension");
    String id = UUID.randomUUID().toString();
    Path dest = root.resolve(id).normalize();
    if (!dest.startsWith(root)) throw new IOException("Invalid storage target");
    Files.write(dest, bytes, StandardOpenOption.CREATE_NEW);
    return new Stored(id, dest.toString(), bytes.length, sha(bytes), ext, expected);
  }

  public Stored copy(Path source, String type, String mime) throws IOException {
    String id = UUID.randomUUID().toString();
    Path dest = root.resolve(id).normalize();
    if (!dest.startsWith(root)) throw new IOException("Invalid storage target");
    Files.copy(source, dest);
    byte[] b = Files.readAllBytes(dest);
    return new Stored(id, dest.toString(), b.length, sha(b), type, mime);
  }

  public Path resolve(String raw) {
    Path p = Path.of(raw).toAbsolutePath().normalize();
    if (!p.startsWith(root)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    return p;
  }

  public void delete(String raw) {
    try {
      Files.deleteIfExists(resolve(raw));
    } catch (IOException ignored) {
    }
  }

  public static String cleanName(String n) {
    if (n == null || n.isBlank()) return "upload";
    String s =
        Path.of(n.replace('\\', '/')).getFileName().toString().replaceAll("[^A-Za-z0-9._ -]", "_");
    return s.length() > 200 ? s.substring(s.length() - 200) : s;
  }

  private static String extension(String n) {
    int i = n.lastIndexOf('.');
    return i < 0 ? "" : n.substring(i + 1).toLowerCase(Locale.ROOT);
  }

  private static String sha(byte[] b) throws IOException {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));
    } catch (NoSuchAlgorithmException e) {
      throw new IOException(e);
    }
  }

  private static boolean matches(byte[] b, String ext) {
    if (b.length < 4) return false;
    return switch (ext) {
      case "pdf" -> ascii(b, 0, "%PDF-");
      case "png" -> (b[0] & 255) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
      case "jpg", "jpeg" -> (b[0] & 255) == 0xff && (b[1] & 255) == 0xd8;
      case "webp" -> ascii(b, 0, "RIFF") && ascii(b, 8, "WEBP");
      case "doc" -> (b[0] & 255) == 0xd0 && (b[1] & 255) == 0xcf;
      case "docx" -> ascii(b, 0, "PK");
      case "txt" -> true;
      default -> false;
    };
  }

  private static boolean ascii(byte[] b, int i, String s) {
    if (b.length < i + s.length()) return false;
    for (int j = 0; j < s.length(); j++) if (b[i + j] != (byte) s.charAt(j)) return false;
    return true;
  }
}
