package org.olaz.instasprite_be.infra.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.extern.slf4j.Slf4j;

import org.olaz.instasprite_be.global.error.exception.FileConvertFailException;

@Slf4j
@Service
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    @Value("${app.upload.base-dir}")
    private String baseUploadDir;

    @Override
    public String upload(MultipartFile file, String filename) {
        try {
            final Path dir = Paths.get(baseUploadDir, filename).getParent();
            if (dir != null && !Files.exists(dir)) {
                Files.createDirectories(dir);
            }
            final Path target = Paths.get(baseUploadDir, filename);
            Files.copy(file.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Saved image locally at {}", target);
            return filename;
        } catch (IOException e) {
            log.error("Failed to save local image {}", filename, e);
            throw new FileConvertFailException();
        }
    }

    @Override
    public void delete(String filename) {
        try {
            final Path target = Paths.get(baseUploadDir, filename);
            Files.deleteIfExists(target);
            log.info("Deleted local image at {}", target);
        } catch (IOException e) {
            log.warn("Failed to delete local image {}", filename, e);
        }
    }

    @Override
    public String generatePresignedPutUrl(String key, String contentType, Duration expiration) {
        return "/api/v1/local-storage/" + key;
    }

    @Override
    public boolean exists(String filename) {
        Path target = Paths.get(baseUploadDir, filename);
        return Files.exists(target);
    }
}
