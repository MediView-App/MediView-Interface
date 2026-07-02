package com.mediview.domain.auditlog.controller;

import com.mediview.domain.admin.dto.PeriodReportResponse;
import com.mediview.domain.auditlog.Audited;
import com.mediview.domain.auditlog.dto.QuarterlyReportResponse;
import com.mediview.domain.auditlog.service.QuarterlyReportService;
import com.mediview.domain.response.ApiResponse;
import com.mediview.domain.user.rbac.Permissions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/reports")
@RequiredArgsConstructor
@Tag(name = "Report (Admin)", description = "Report generation APIs")
@SecurityRequirement(name = "BearerAuth")
public class QuarterlyReportController {

    private final QuarterlyReportService reportService;

    @PostMapping("/quarterly")
    @Operation(summary = "Generate a period (yyyy-MM) aggregation report")
    @PreAuthorize("hasAuthority('" + Permissions.REPORT_GENERATE + "')")
    @Audited(action = "GENERATE_REPORT", targetType = "Report")
    public ResponseEntity<ApiResponse<PeriodReportResponse>> generate(@RequestParam String period) {
        PeriodReportResponse result = reportService.generateReport(period);
        return ResponseEntity.status(HttpStatus.CREATED).body(
                ApiResponse.<PeriodReportResponse>builder()
                        .statusCode(HttpStatus.CREATED.value())
                        .message("Report generated")
                        .data(result)
                        .build()
        );
    }

    @GetMapping("/quarterly")
    @Operation(summary = "List generated reports")
    @PreAuthorize("hasAuthority('" + Permissions.REPORT_GENERATE + "')")
    public ResponseEntity<ApiResponse<List<QuarterlyReportResponse>>> list() {
        List<QuarterlyReportResponse> result = reportService.getAllReports();
        return ResponseEntity.ok(
                ApiResponse.<List<QuarterlyReportResponse>>builder()
                        .statusCode(HttpStatus.OK.value())
                        .message("Reports retrieved")
                        .data(result)
                        .build()
        );
    }

    @GetMapping("/{id}/download")
    @Operation(summary = "Download report as CSV")
    @PreAuthorize("hasAuthority('" + Permissions.REPORT_GENERATE + "')")
    @Audited(action = "DOWNLOAD_REPORT", targetType = "Report")
    public ResponseEntity<byte[]> download(@PathVariable Long id) {
        String csv = reportService.downloadCsv(id);
        byte[] body = csv.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"report-" + id + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(body);
    }
}
