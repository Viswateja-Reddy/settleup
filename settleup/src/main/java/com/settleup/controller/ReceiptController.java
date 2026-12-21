package com.settleup.controller;

import java.time.Instant;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.settleup.dto.ApiResponse;
import com.settleup.service.ReceiptService;
import com.settleup.service.ReceiptService.ReceiptDownload;
import com.settleup.service.ReceiptService.ReceiptResponse;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses/{expenseId}/receipt")
public class ReceiptController {

    private final ReceiptService receiptService;

    public ReceiptController(ReceiptService receiptService) {
        this.receiptService = receiptService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ReceiptResponse>> uploadReceipt(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {

        ReceiptResponse response = receiptService.uploadReceipt(
                groupId, expenseId, file, authentication.getName()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(
                new ApiResponse<>(true, "Receipt uploaded successfully", response, Instant.now())
        );
    }

    @GetMapping
    public ResponseEntity<Resource> downloadReceipt(
            @PathVariable Long groupId,
            @PathVariable Long expenseId,
            Authentication authentication) {

        ReceiptDownload download = receiptService.downloadReceipt(
                groupId, expenseId, authentication.getName()
        );

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + download.originalFileName() + "\""
                )
                .body(download.resource());
    }
}
