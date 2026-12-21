package com.settleup.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.settleup.entity.Expense;
import com.settleup.entity.ReceiptMetadata;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.ReceiptMetadataRepository;
import com.settleup.repository.UserRepository;

@Service
public class ReceiptService {

    private static final long MAX_FILE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "application/pdf"
    );
    private static final Map<String, String> CONTENT_TYPE_TO_EXT = Map.of(
            "image/jpeg", ".jpg",
            "image/png", ".png",
            "application/pdf", ".pdf"
    );

    public record ReceiptResponse(
            Long id,
            Long expenseId,
            String originalFileName,
            String contentType,
            long fileSize,
            Long uploadedByUserId,
            Instant createdAt
    ) {
    }

    public record ReceiptDownload(
            Resource resource,
            String originalFileName,
            String contentType
    ) {
    }

    private final ReceiptMetadataRepository receiptRepository;
    private final ExpenseRepository expenseRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final Path uploadRoot;

    public ReceiptService(
            ReceiptMetadataRepository receiptRepository,
            ExpenseRepository expenseRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository,
            @Value("${app.upload.dir:./uploads/receipts}") String uploadDir) {
        this.receiptRepository = receiptRepository;
        this.expenseRepository = expenseRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
        this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    }

    @Transactional
    public ReceiptResponse uploadReceipt(
            Long groupId,
            Long expenseId,
            MultipartFile file,
            String userEmail) {

        User user = getUserByEmail(userEmail);
        verifyMember(groupId, user.getId());

        Expense expense = expenseRepository.findWithDetailsByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt file cannot be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt file exceeds 5MB limit");
        }

        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Unsupported file type. Allowed: image/jpeg, image/png, application/pdf"
            );
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to read uploaded file");
        }

        if (!matchesMagicBytes(contentType, bytes)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "File content does not match declared content type"
            );
        }

        try {
            Files.createDirectories(uploadRoot);
            String ext = CONTENT_TYPE_TO_EXT.get(contentType);
            String storedName = UUID.randomUUID() + ext;
            Path target = uploadRoot.resolve(storedName).normalize();
            if (!target.startsWith(uploadRoot)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid storage path");
            }
            Files.write(target, bytes);

            // Replace existing receipt if present
            receiptRepository.findByExpense_Id(expenseId).ifPresent(existing -> {
                try {
                    Files.deleteIfExists(Paths.get(existing.getStoragePath()));
                } catch (IOException ignored) {
                }
                receiptRepository.delete(existing);
                receiptRepository.flush();
            });

            String safeOriginalName = sanitizeFileName(file.getOriginalFilename(), "receipt" + ext);
            ReceiptMetadata metadata = new ReceiptMetadata(
                    expense,
                    user,
                    storedName,
                    safeOriginalName,
                    contentType,
                    bytes.length,
                    target.toString()
            );

            ReceiptMetadata saved = receiptRepository.save(metadata);
            return new ReceiptResponse(
                    saved.getId(),
                    expenseId,
                    saved.getOriginalFileName(),
                    saved.getContentType(),
                    saved.getFileSize(),
                    user.getId(),
                    saved.getCreatedAt()
            );
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to store receipt file");
        }
    }

    @Transactional(readOnly = true)
    public ReceiptDownload downloadReceipt(Long groupId, Long expenseId, String userEmail) {
        User user = getUserByEmail(userEmail);
        verifyMember(groupId, user.getId());

        expenseRepository.findWithDetailsByIdAndGroupId(expenseId, groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        ReceiptMetadata metadata = receiptRepository.findByExpense_Id(expenseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));

        try {
            Path path = Paths.get(metadata.getStoragePath()).normalize();
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt file not found on disk");
            }
            return new ReceiptDownload(resource, metadata.getOriginalFileName(), metadata.getContentType());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to load receipt file");
        }
    }

    private boolean matchesMagicBytes(String contentType, byte[] bytes) {
        if (bytes.length < 4) {
            return false;
        }
        return switch (contentType) {
            case "image/jpeg" -> (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF;
            case "image/png" -> (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
            case "application/pdf" -> bytes[0] == 0x25 && bytes[1] == 0x50 && bytes[2] == 0x44 && bytes[3] == 0x46;
            default -> false;
        };
    }

    private String sanitizeFileName(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String base = Paths.get(raw).getFileName().toString();
        String cleaned = base.replaceAll("[^a-zA-Z0-9._-]", "_");
        return cleaned.isBlank() ? fallback : cleaned;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void verifyMember(Long groupId, Long userId) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this group");
        }
    }
}
