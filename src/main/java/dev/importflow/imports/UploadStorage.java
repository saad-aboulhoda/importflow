package dev.importflow.imports;

import dev.importflow.shared.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.UUID;

@Component
public class UploadStorage {
    private final Path directory;
    private final long limit;
    public UploadStorage(ImportSettings settings) throws IOException {
        directory = settings.storageDirectory().toAbsolutePath().normalize();
        limit = settings.maxUploadBytes();
        Files.createDirectories(directory);
    }
    public String store(MultipartFile file) throws IOException {
        if (file.isEmpty()) { throw ApiException.badRequest("Upload a nonempty UTF-8 CSV file"); }
        if (file.getSize() > limit) { throw tooLarge(); }
        String key = UUID.randomUUID() + ".csv";
        Path temporary = directory.resolve(key + ".part");
        Path target = resolve(key);
        try {
            try (var input = file.getInputStream(); var output = FileChannel.open(temporary, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                byte[] buffer = new byte[16384];
                long copied = 0;
                int length;
                while ((length = input.read(buffer)) != -1) {
                    copied += length;
                    if (copied > limit) { throw tooLarge(); }
                    ByteBuffer bytes = ByteBuffer.wrap(buffer, 0, length);
                    while (bytes.hasRemaining()) { output.write(bytes); }
                }
                if (copied == 0) { throw ApiException.badRequest("Upload a nonempty UTF-8 CSV file"); }
                output.force(true);
            }
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary, target); }
            return key;
        } finally { Files.deleteIfExists(temporary); }
    }
    public Path resolve(String key) {
        if (key == null || !key.matches("[0-9a-f-]{36}\\.csv")) { throw new IllegalArgumentException("Invalid internal storage key"); }
        return directory.resolve(key);
    }
    public void delete(String key) throws IOException { Files.deleteIfExists(resolve(key)); }
    private static ApiException tooLarge() { return new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "UPLOAD_TOO_LARGE", "CSV exceeds the configured upload limit"); }
}
