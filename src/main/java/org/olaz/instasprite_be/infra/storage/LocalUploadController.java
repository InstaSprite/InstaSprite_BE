package org.olaz.instasprite_be.infra.storage;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;

import lombok.extern.slf4j.Slf4j;

/**
 * Endpoint for local development testing to simulate S3 PUT presigned URLs.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/local-storage")
@ConditionalOnProperty(name = "storage.type", havingValue = "local", matchIfMissing = true)
public class LocalUploadController {

    @Value("${app.upload.base-dir}")
    private String baseUploadDir;

    @PutMapping("/**")
    public void uploadFile(HttpServletRequest request) throws IOException {
        String uri = request.getRequestURI();
        String prefix = "/api/v1/local-storage/";
        int index = uri.indexOf(prefix);
        if (index == -1) {
            log.error("Invalid local upload URI: {}", uri);
            return;
        }
        
        String key = uri.substring(index + prefix.length());
        Path target = Paths.get(baseUploadDir, key);
        
        if (target.getParent() != null && !Files.exists(target.getParent())) {
            Files.createDirectories(target.getParent());
        }

        try (InputStream in = request.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
            log.info("Local dev upload: saved to {}", target);
        }
    }
}
