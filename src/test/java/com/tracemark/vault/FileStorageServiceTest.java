package com.tracemark.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

class FileStorageServiceTest {
  @TempDir Path temp;

  @Test
  void savesAndCopiesToIndependentFiles() throws Exception {
    FileStorageService storage = new FileStorageService(temp.toString());
    byte[] contents = "%PDF-1.7\nexample".getBytes();
    var original =
        storage.save(new MockMultipartFile("file", "report.pdf", "application/pdf", contents));
    var copy = storage.copy(storage.resolve(original.path()), original.type(), original.mime());

    assertNotEquals(original.path(), copy.path());
    assertArrayEquals(contents, Files.readAllBytes(storage.resolve(original.path())));
    assertArrayEquals(contents, Files.readAllBytes(storage.resolve(copy.path())));
    assertEquals(original.hash(), copy.hash());
  }

  @Test
  void rejectsFileWhoseSignatureDoesNotMatchItsExtension() throws Exception {
    FileStorageService storage = new FileStorageService(temp.toString());
    var upload =
        new MockMultipartFile("file", "fake.pdf", "application/pdf", "not a PDF".getBytes());
    assertThrows(ResponseStatusException.class, () -> storage.save(upload));
  }
}
