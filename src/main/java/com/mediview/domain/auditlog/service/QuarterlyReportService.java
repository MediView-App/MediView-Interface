package com.mediview.domain.auditlog.service;

import com.mediview.domain.admin.dto.PeriodReportResponse;
import com.mediview.domain.auditlog.dto.QuarterlyReportResponse;

import java.util.List;

public interface QuarterlyReportService {

    /** 기간(yyyy-MM) 집계 보고서를 생성한다. 생성자는 인증된 관리자로 기록한다. */
    PeriodReportResponse generateReport(String period);

    List<QuarterlyReportResponse> getAllReports();

    /** 저장된 보고서를 CSV 문자열로 재생성한다. */
    String downloadCsv(Long reportId);
}
