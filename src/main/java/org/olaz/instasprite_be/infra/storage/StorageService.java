package org.olaz.instasprite_be.infra.storage;

import java.time.Duration;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    String upload(MultipartFile file, String filename);
    void delete(String filename);
    String generatePresignedPutUrl(String key, String contentType, Duration expiration);
    boolean exists(String key);
}
