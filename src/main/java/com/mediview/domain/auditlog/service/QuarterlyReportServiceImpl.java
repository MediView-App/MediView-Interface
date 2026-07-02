package com.mediview.domain.auditlog.service;

import com.mediview.domain.admin.dto.PeriodReportResponse;
import com.mediview.domain.admin.service.AdminStatsService;
import com.mediview.domain.auditlog.dto.QuarterlyReportResponse;
import com.mediview.domain.auditlog.entity.QuarterlyReport;
import com.mediview.domain.auditlog.repository.QuarterlyReportRepository;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.global.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class QuarterlyReportServiceImpl implements QuarterlyReportService {

    private final QuarterlyReportRepository reportRepository;
    private final AdminStatsService adminStatsService;

    @Override
    @Transactional
    public PeriodReportResponse generateReport(String period) {
        YearMonth month = parsePeriod(period);

        // 생성자는 클라이언트가 보낸 값이 아니라 인증된 관리자로 기록한다(위조 방지).
        Long generatedBy = SecurityUtils.getCurrentUserId();

        QuarterlyReport report = QuarterlyReport.builder()
                .period(period)
                .generatedBy(generatedBy)
                .build();
        reportRepository.save(report);

        PeriodReportResponse metrics = metricsFor(month, period);
        metrics.setId(report.getId());
        metrics.setGeneratedBy(generatedBy);
        metrics.setCreatedAt(report.getCreatedAt());
        return metrics;
    }

    @Override
    public List<QuarterlyReportResponse> getAllReports() {
        return reportRepository.findAll().stream()
                .map(r -> QuarterlyReportResponse.builder()
                        .id(r.getId())
                        .period(r.getPeriod())
                        .generatedBy(r.getGeneratedBy())
                        .fileKey(r.getFileKey())
                        .createdAt(r.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    public String downloadCsv(Long reportId) {
        QuarterlyReport report = reportRepository.findById(reportId)
                .orElseThrow(() -> new NotFoundException("Report not found: " + reportId));
        PeriodReportResponse m = metricsFor(parsePeriod(report.getPeriod()), report.getPeriod());

        StringBuilder sb = new StringBuilder();
        sb.append("metric,value\n");
        sb.append("period,").append(report.getPeriod()).append('\n');
        sb.append("newUsers,").append(m.getNewUsers()).append('\n');
        sb.append("newAppointments,").append(m.getNewAppointments()).append('\n');
        sb.append("paidPaymentCount,").append(m.getPaidPaymentCount()).append('\n');
        sb.append("grossRevenue,").append(m.getGrossRevenue()).append('\n');
        sb.append("refundedAmount,").append(m.getRefundedAmount()).append('\n');
        sb.append("netRevenue,").append(m.getNetRevenue()).append('\n');
        sb.append("platformFee,").append(m.getPlatformFee()).append('\n');
        sb.append("kycVerified,").append(m.getKycVerified()).append('\n');
        return sb.toString();
    }

    private PeriodReportResponse metricsFor(YearMonth month, String period) {
        LocalDateTime from = month.atDay(1).atStartOfDay();
        LocalDateTime to = month.plusMonths(1).atDay(1).atStartOfDay();
        return adminStatsService.periodMetrics(period, from, to);
    }

    private YearMonth parsePeriod(String period) {
        try {
            return YearMonth.parse(period);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("보고서 기간 형식이 올바르지 않습니다(yyyy-MM): " + period);
        }
    }
}
