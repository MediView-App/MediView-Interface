package com.mediview.domain.document.pdf;

import org.junit.jupiter.api.Test;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 서식 템플릿이 EL/구문 오류 없이 렌더링되고, 그 HTML 이 유효한 PDF 로 변환되는지 검증한다.
 * 처방전/진료내역서/일반 세 서식 + 본문 JSON 이 비어 있는 폴백 경로를 모두 확인한다.
 */
class DocumentTemplateRenderTest {

    private final HtmlToPdf htmlToPdf = new HtmlToPdf();

    private SpringTemplateEngine engine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }

    private Context baseContext() {
        Context ctx = new Context();
        ctx.setVariable("typeLabel", "처방전");
        ctx.setVariable("issueNo", "MV-2026-000123");
        ctx.setVariable("issuedAt", "2026-07-01 10:00");
        ctx.setVariable("issuedDate", "2026-07-01");
        ctx.setVariable("patientName", "홍길동");
        ctx.setVariable("patientBirth", "1990-01-01");
        ctx.setVariable("patientGender", "남");
        ctx.setVariable("patientAge", "35세");
        ctx.setVariable("doctorName", "김의사");
        ctx.setVariable("specialty", "내과");
        ctx.setVariable("orgName", "서울 메디뷰 의원");
        ctx.setVariable("orgAddress", "서울시 강남구 테헤란로 1");
        ctx.setVariable("orgPhone", "02-000-0000");
        ctx.setVariable("orgBizNo", "123-45-67890");
        ctx.setVariable("rawText", null);
        // 진위확인 QR(실제 data URI 로 img 렌더링 경로까지 검증)
        String verifyUrl = "https://app.mediview.example.com/verify?doc=1&code=abcdef0123456789abcd";
        ctx.setVariable("verifyUrl", verifyUrl);
        ctx.setVariable("verifyCode", "abcdef0123456789abcd");
        ctx.setVariable("qr", QrCodes.pngDataUri(verifyUrl, 120));
        return ctx;
    }

    private void assertPdf(String html) {
        byte[] pdf = htmlToPdf.convert(html);
        assertThat(new String(pdf, 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        assertThat(pdf.length).isGreaterThan(5_000);
    }

    @Test
    void prescriptionWithDrugs() {
        Context ctx = baseContext();
        ctx.setVariable("c", Map.of(
                "diagnosis", "급성 상기도감염 (J06.9)",
                "drugs", List.of(
                        Map.of("name", "아세트아미노펜정 500mg", "dose", "1정", "freqPerDay", 3, "days", 5, "usage", "매 식후 30분"),
                        Map.of("name", "슈다페드정", "dose", "1정", "freqPerDay", 2, "days", 3, "usage", "아침·저녁 식후")),
                "dispenseDays", 5,
                "notes", "충분한 수분을 섭취하세요."));
        assertPdf(engine().process("documents/prescription", ctx));
    }

    @Test
    void prescriptionWithoutDrugsFallsBack() {
        Context ctx = baseContext();
        ctx.setVariable("c", Map.of());
        assertPdf(engine().process("documents/prescription", ctx));
    }

    @Test
    void medicalRecord() {
        Context ctx = baseContext();
        ctx.setVariable("typeLabel", "진료내역서");
        ctx.setVariable("c", Map.of(
                "diagnosis", "급성 위염 (K29.7)",
                "visitDate", "2026-07-01",
                "treatment", "약물치료 및 경과관찰",
                "notes", "3일 후 증상 지속 시 재진 권고"));
        assertPdf(engine().process("documents/medical-record", ctx));
    }

    @Test
    void genericWithRawText() {
        Context ctx = baseContext();
        ctx.setVariable("typeLabel", "진료확인서");
        ctx.setVariable("c", Map.of());
        ctx.setVariable("rawText", "상기 환자는 본원에서 진료를 받았음을 확인합니다.");
        assertPdf(engine().process("documents/generic", ctx));
    }
}
