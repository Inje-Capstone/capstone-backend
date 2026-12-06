package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

import java.time.Duration;

@Slf4j
@Component
public class TicketImageStorage {

    private final String bucket;
    private final S3Client s3;

    public TicketImageStorage(
            @Value("${app.tickets.bucket}") String bucket,
            @Value("${app.tickets.region}") String region
    ) {
        this.bucket = bucket;

        if (bucket.isBlank() != region.isBlank()) {
            throw new IllegalArgumentException("티켓 S3 버킷과 리전을 함께 설정해주세요.");
        }

        this.s3 = bucket.isBlank() ? null : S3Client.builder()
                .region(Region.of(region))
                .overrideConfiguration(config -> config
                        .apiCallAttemptTimeout(Duration.ofSeconds(4))
                        .apiCallTimeout(Duration.ofSeconds(10)))
                .build();
    }

    public void put(String key, String mediaType, byte[] bytes) {
        if (s3 == null) {
            throw new BusinessException(ErrorCode.TICKET_STORAGE_UNAVAILABLE);
        }

        try {
            s3.putObject(
                    request -> request.bucket(bucket).key(key).contentType(mediaType),
                    RequestBody.fromBytes(bytes)
            );
        } catch (SdkException exception) {
            log.warn("티켓 이미지 S3 저장 실패", exception);
            throw new BusinessException(ErrorCode.TICKET_STORAGE_UNAVAILABLE);
        }
    }
    void deleteAfterRollback(String key) {
        if (s3 == null) {
            return;
        }

        try {
            s3.deleteObject(request -> request.bucket(bucket).key(key));
        } catch (SdkException exception) {
            log.warn("롤백된 티켓 이미지 삭제 실패: key={}", key, exception);
        }
    }

    boolean isAvailable() {
        return s3 != null;
    }

    void delete(String key) {
        if (!isAvailable()) {
            throw new BusinessException(ErrorCode.TICKET_STORAGE_UNAVAILABLE);
        }

        s3.deleteObject(request -> request.bucket(bucket).key(key));
    }

    @PreDestroy
    void close() {
        if (s3 != null) {
            s3.close();
        }
    }
}