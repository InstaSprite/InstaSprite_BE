package org.olaz.instasprite_be.infra.storage;

import java.io.InputStream;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

import org.olaz.instasprite_be.global.error.exception.FileConvertFailException;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "storage.type", havingValue = "s3")
public class S3StorageService implements StorageService {

    private final S3Client s3Client;
    private final S3Presigner s3Presigner;

    @Value("${aws.s3.bucket}")
    private String bucketName;

    @Value("${aws.s3.cdn.prefix:}")
    private String cdnPrefix;

    @Override
    public String upload(MultipartFile file, String filename) {
        try {
            PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                    .bucket(bucketName)
                    .key(filename)
                    .contentType(file.getContentType())
                    .build();

            try (InputStream is = file.getInputStream()) {
                s3Client.putObject(putObjectRequest, RequestBody.fromInputStream(is, file.getSize()));
            }

            log.info("Saved image to S3 at {}/{}", bucketName, filename);

            if (cdnPrefix != null && !cdnPrefix.isBlank()) {
                String prefix = cdnPrefix.endsWith("/") ? cdnPrefix : cdnPrefix + "/";
                return prefix + filename;
            }
            return filename;
        } catch (Exception e) {
            log.error("Failed to upload image to S3: {}", filename, e);
            throw new FileConvertFailException();
        }
    }

    @Override
    public void delete(String filename) {
        String objectKey = filename;
        if (cdnPrefix != null && !cdnPrefix.isBlank() && filename.startsWith(cdnPrefix)) {
            String prefix = cdnPrefix.endsWith("/") ? cdnPrefix : cdnPrefix + "/";
            objectKey = filename.substring(prefix.length());
        }

        try {
            DeleteObjectRequest deleteObjectRequest = DeleteObjectRequest.builder()
                    .bucket(bucketName)
                    .key(objectKey)
                    .build();

            s3Client.deleteObject(deleteObjectRequest);
            log.info("Deleted image from S3 at {}/{}", bucketName, objectKey);
        } catch (Exception e) {
            log.warn("Failed to delete image from S3: {}", objectKey, e);
        }
    }

    @Override
    public String generatePresignedPutUrl(String key, String contentType, Duration expiration) {
        PutObjectRequest putObjectRequest = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(key)
                .contentType(contentType)
                .build();

        PutObjectPresignRequest presignRequest = PutObjectPresignRequest.builder()
                .signatureDuration(expiration)
                .putObjectRequest(putObjectRequest)
                .build();

        return s3Presigner.presignPutObject(presignRequest).url().toString();
    }

    @Override
    public boolean exists(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder()
                    .bucket(bucketName)
                    .key(key)
                    .build());
            return true;
        } catch (NoSuchKeyException e) {
            return false;
        }
    }

    public String buildPublicUrl(String key) {
        if (cdnPrefix != null && !cdnPrefix.isBlank()) {
            String prefix = cdnPrefix.endsWith("/") ? cdnPrefix : cdnPrefix + "/";
            return prefix + key;
        }
        return key;
    }
}
