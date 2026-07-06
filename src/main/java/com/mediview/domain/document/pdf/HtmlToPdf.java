package com.mediview.domain.document.pdf;

import com.openhtmltopdf.outputdevice.helper.BaseRendererBuilder.FontStyle;
import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import org.jsoup.Jsoup;
import org.jsoup.helper.W3CDom;
import org.jsoup.nodes.Document.OutputSettings.Syntax;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;

/**
 * HTML(Thymeleaf 렌더링 결과) → PDF 변환기.
 *
 * - jsoup 로 HTML 을 관대하게 파싱한 뒤 W3C DOM 으로 변환해 openhtmltopdf 에 전달한다
 *   (Thymeleaf HTML5 출력이 엄격한 XHTML 이 아니어도 안전).
 * - 한글이 깨지지 않도록 Nanum Gothic(정규/볼드) TTF 를 PDF 에 임베드한다.
 */
@Component
public class HtmlToPdf {

    private static final String FONT_FAMILY = "Nanum Gothic";
    private static final String FONT_REGULAR = "fonts/NanumGothic-Regular.ttf";
    private static final String FONT_BOLD = "fonts/NanumGothic-Bold.ttf";

    public byte[] convert(String html) {
        org.jsoup.nodes.Document jsoupDoc = Jsoup.parse(html);
        jsoupDoc.outputSettings().syntax(Syntax.xml);
        org.w3c.dom.Document w3c = new W3CDom().fromJsoup(jsoupDoc);

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            builder.withW3cDocument(w3c, null);
            builder.useFont(() -> openFont(FONT_REGULAR), FONT_FAMILY, 400, FontStyle.NORMAL, true);
            builder.useFont(() -> openFont(FONT_BOLD), FONT_FAMILY, 700, FontStyle.NORMAL, true);
            builder.toStream(out);
            builder.run();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("PDF 생성에 실패했습니다.", e);
        }
    }

    private static java.io.InputStream openFont(String path) {
        try {
            return new ClassPathResource(path).getInputStream();
        } catch (java.io.IOException e) {
            throw new IllegalStateException("폰트 로드 실패: " + path, e);
        }
    }
}
