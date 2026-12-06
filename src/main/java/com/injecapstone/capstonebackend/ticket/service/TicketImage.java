package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

record TicketImage(byte[] bytes, String mediaType, String hash) {

    private static final long MAX_BYTES = 5 * 1024 * 1024;
    private static final long MAX_PIXELS = 24_000_000;

    static TicketImage read(MultipartFile file) {
        if (file.isEmpty()) {
            throw new BusinessException(ErrorCode.TICKET_IMAGE_INVALID);
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BusinessException(ErrorCode.TICKET_IMAGE_TOO_LARGE);
        }

        try {
            byte[] bytes = file.getBytes();
            try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(input);
                if (!readers.hasNext()) {
                    throw new BusinessException(ErrorCode.TICKET_IMAGE_INVALID);
                }

                var reader = readers.next();
                try {
                    String mediaType = switch (reader.getFormatName()) {
                        case "JPEG", "jpeg" -> "image/jpeg";
                        case "PNG", "png" -> "image/png";
                        default -> throw new BusinessException(ErrorCode.TICKET_IMAGE_INVALID);
                    };
                    reader.setInput(input, true, true);
                    long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                    if (pixels > MAX_PIXELS) {
                        throw new BusinessException(ErrorCode.TICKET_IMAGE_RESOLUTION_TOO_LARGE);
                    }
                    return new TicketImage(bytes, mediaType, sha256(bytes));
                } finally {
                    reader.dispose();
                }
            }
        } catch (IOException exception) {
            throw new BusinessException(ErrorCode.TICKET_IMAGE_INVALID);
        }
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}