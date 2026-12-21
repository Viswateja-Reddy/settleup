package com.settleup.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.service.ReportService;

@RestController
@RequestMapping("/api/groups/{groupId}/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/expenses.csv")
    public ResponseEntity<byte[]> downloadExpensesCsv(
            @PathVariable Long groupId,
            Authentication authentication) {

        byte[] csv = reportService.generateGroupExpensesCsv(groupId, authentication.getName());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"group-" + groupId + "-expenses.csv\"")
                .body(csv);
    }

    @GetMapping("/settlements.csv")
    public ResponseEntity<byte[]> downloadSettlementsCsv(
            @PathVariable Long groupId,
            Authentication authentication) {

        byte[] csv = reportService.generateGroupSettlementsCsv(groupId, authentication.getName());
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"group-" + groupId + "-settlements.csv\"")
                .body(csv);
    }

    @GetMapping("/expenses.pdf")
    public ResponseEntity<byte[]> downloadExpensesPdf(
            @PathVariable Long groupId,
            Authentication authentication) {

        byte[] pdf = reportService.generateGroupExpensesPdf(groupId, authentication.getName());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"group-" + groupId + "-expenses.pdf\"")
                .body(pdf);
    }
}
