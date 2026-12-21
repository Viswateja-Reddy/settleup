package com.settleup.service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.settleup.entity.Expense;
import com.settleup.entity.Group;
import com.settleup.entity.Settlement;
import com.settleup.entity.User;
import com.settleup.repository.ExpenseRepository;
import com.settleup.repository.GroupMemberRepository;
import com.settleup.repository.GroupRepository;
import com.settleup.repository.SettlementRepository;
import com.settleup.repository.UserRepository;

@Service
public class ReportService {

    private final ExpenseRepository expenseRepository;
    private final SettlementRepository settlementRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;

    public ReportService(
            ExpenseRepository expenseRepository,
            SettlementRepository settlementRepository,
            GroupRepository groupRepository,
            GroupMemberRepository groupMemberRepository,
            UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.settlementRepository = settlementRepository;
        this.groupRepository = groupRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public byte[] generateGroupExpensesCsv(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId());

        List<Expense> expenses = expenseRepository.findAllWithDetailsByGroupId(groupId);
        StringBuilder sb = new StringBuilder();
        sb.append("ExpenseID,Description,Category,Amount,Currency,SplitType,PaidBy,CreatedAt\n");
        BigDecimal total = BigDecimal.ZERO;
        for (Expense e : expenses) {
            total = total.add(e.getAmount());
            sb.append(e.getId()).append(',')
                    .append(escapeCsv(e.getDescription())).append(',')
                    .append(escapeCsv(e.getCategory() != null ? e.getCategory() : "")).append(',')
                    .append(e.getAmount()).append(',')
                    .append(e.getCurrency()).append(',')
                    .append(e.getSplitType()).append(',')
                    .append(escapeCsv(e.getPaidBy().getName())).append(',')
                    .append(e.getCreatedAt()).append('\n');
        }
        sb.append(",TOTAL,,").append(total).append(",INR,,,\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] generateGroupSettlementsCsv(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        getGroup(groupId);
        verifyMember(groupId, user.getId());

        List<Settlement> settlements = settlementRepository.findAllWithDetailsByGroupId(groupId);
        StringBuilder sb = new StringBuilder();
        sb.append("SettlementID,PaidBy,PaidTo,Amount,Status,Note,CreatedAt\n");
        BigDecimal total = BigDecimal.ZERO;
        for (Settlement s : settlements) {
            total = total.add(s.getAmount());
            sb.append(s.getId()).append(',')
                    .append(escapeCsv(s.getPaidBy().getName())).append(',')
                    .append(escapeCsv(s.getPaidTo().getName())).append(',')
                    .append(s.getAmount()).append(',')
                    .append(s.getStatus()).append(',')
                    .append(escapeCsv(s.getNote() != null ? s.getNote() : "")).append(',')
                    .append(s.getCreatedAt()).append('\n');
        }
        sb.append(",TOTAL,,").append(total).append(",,,\n");
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Transactional(readOnly = true)
    public byte[] generateGroupExpensesPdf(Long groupId, String userEmail) {
        User user = getUserByEmail(userEmail);
        Group group = getGroup(groupId);
        verifyMember(groupId, user.getId());

        List<Expense> expenses = expenseRepository.findAllWithDetailsByGroupId(groupId);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document document = new Document();
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10);

            document.add(new Paragraph("SettleUp Expense Report - " + group.getName(), titleFont));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.addCell("Description");
            table.addCell("Category");
            table.addCell("Amount (INR)");
            table.addCell("Paid By");
            table.addCell("Split Type");

            BigDecimal total = BigDecimal.ZERO;
            for (Expense e : expenses) {
                total = total.add(e.getAmount());
                table.addCell(e.getDescription());
                table.addCell(e.getCategory() != null ? e.getCategory() : "-");
                table.addCell(e.getAmount().toPlainString());
                table.addCell(e.getPaidBy().getName());
                table.addCell(e.getSplitType().name());
            }

            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Total Group Expenses: INR " + total.toPlainString(), bodyFont));
            document.close();

            return out.toByteArray();
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to generate PDF report");
        }
    }

    private String escapeCsv(String val) {
        if (val == null) {
            return "";
        }
        String escaped = val.replace("\"", "\"\"");
        if (escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")) {
            return "\"" + escaped + "\"";
        }
        return escaped;
    }

    private User getUserByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private Group getGroup(Long groupId) {
        return groupRepository.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Group not found"));
    }

    private void verifyMember(Long groupId, Long userId) {
        if (!groupMemberRepository.existsByGroup_IdAndUser_Id(groupId, userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not a member of this group");
        }
    }
}
