package com.mediview.domain.document.pdf;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * HTML→PDF 변환 스모크 테스트. 한글 폰트 임베드 + openhtmltopdf 파이프라인이
 * 실제로 유효한 PDF 를 생성하는지 검증한다(가장 깨지기 쉬운 부분).
 */
class HtmlToPdfTest {

    @Test
    void generatesValidPdfWithKoreanText() {
        HtmlToPdf sut = new HtmlToPdf();

        String html = """
                <!DOCTYPE html>
                <html><head><meta charset="UTF-8"/>
                <style>body { font-family: "Nanum Gothic", sans-serif; }</style>
                </head><body>
                <h1>처 방 전</h1>
                <p>환자: 홍길동 (남, 35세)</p>
                <p>진단명: 급성 상기도감염</p>
                </body></html>
                """;

        byte[] pdf = sut.convert(html);

        assertThat(pdf).isNotEmpty();
        // 유효한 PDF 는 "%PDF-" 매직으로 시작한다.
        String magic = new String(pdf, 0, 5, StandardCharsets.ISO_8859_1);
        assertThat(magic).isEqualTo("%PDF-");
        // 폰트가 임베드되면 파일이 충분히 커진다(빈 페이지 방지 회귀 가드).
        assertThat(pdf.length).isGreaterThan(5_000);
    }
}
