package org.olaz.instasprite_be.infra.storage;

import org.springframework.web.multipart.MultipartFile;

public interface StorageService {
    String upload(MultipartFile file, String filename);
    void delete(String filename);
}
