package com.mediview.domain.document.pdf;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.document.entity.Document;
import com.mediview.domain.document.repository.DocumentRepository;
import com.mediview.domain.enums.DocumentStatus;
import com.mediview.domain.enums.DocumentType;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.organization.entity.DoctorProfile;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.organization.repository.DoctorProfileRepository;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.ITemplateEngine;
import org.thymeleaf.context.Context;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 발급된 전자문서를 서식(Thymeleaf) 기반 PDF 로 렌더링한다.
 *
 * - 처방전/진료내역서는 전용 서식을 사용하고, 그 외 문서는 일반 서식으로 폴백한다.
 * - 본문 상세(약품 목록, 진단명 등)는 {@code Document.content} 에 저장된 JSON 을 파싱해 채운다.
 *   JSON 이 아니면 일반 텍스트 본문으로 취급한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentPdfService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final DocumentRepository documentRepository;
    private final UserProfileRepository userProfileRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final AccessGuard accessGuard;
    private final ITemplateEngine templateEngine;
    private final ObjectMapper objectMapper;
    private final HtmlToPdf htmlToPdf;
    private final com.mediview.domain.document.service.DocumentVerificationService verificationService;

    /** 문서 종류별 서식 템플릿(classpath:/templates/) 매핑. */
    private String templateFor(DocumentType type) {
        return switch (type) {
            case PRESCRIPTION -> "documents/prescription";
            case MEDICAL_RECORD -> "documents/medical-record";
            default -> "documents/generic";
        };
    }

    public record RenderedPdf(byte[] bytes, String fileName) {
    }

    public RenderedPdf render(Long documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new NotFoundException("Document not found: " + documentId));

        Appointment appointment = doc.getAppointment();
        // 열람은 진료 참여자(환자/담당의)만 가능하다.
        accessGuard.assertAppointmentParticipant(appointment);

        // 발급 완료된 문서만 출력할 수 있다.
        if (doc.getStatus() != DocumentStatus.ISSUED) {
            throw new BadRequestException("발급 완료된 문서만 다운로드할 수 있습니다.");
        }

        Context context = buildContext(doc, appointment);
        String html = templateEngine.process(templateFor(doc.getType()), context);
        byte[] bytes = htmlToPdf.convert(html);

        String fileName = "MediView_" + doc.getType().name().toLowerCase() + "_" + doc.getId() + ".pdf";
        return new RenderedPdf(bytes, fileName);
    }

    private Context buildContext(Document doc, Appointment appointment) {
        UserProfile patient = userProfileRepository.findByUserId(appointment.getPatient().getId()).orElse(null);
        UserProfile doctor = userProfileRepository.findByUserId(appointment.getDoctor().getId()).orElse(null);
        DoctorProfile doctorProfile = doctorProfileRepository.findByUserId(appointment.getDoctor().getId()).orElse(null);
        Organization org = appointment.getOrganization();

        LocalDateTime issuedAt = doc.getIssuedAt() != null ? doc.getIssuedAt() : doc.getCreatedAt();

        Context ctx = new Context();
        ctx.setVariable("typeLabel", typeLabel(doc.getType()));
        ctx.setVariable("issueNo", issueNo(doc, issuedAt));
        ctx.setVariable("issuedAt", issuedAt != null ? issuedAt.format(DATE_TIME) : "-");
        ctx.setVariable("issuedDate", issuedAt != null ? issuedAt.format(DATE) : "-");

        ctx.setVariable("patientName", patient != null ? patient.getName() : "-");
        ctx.setVariable("patientBirth", patient != null && patient.getBirthdate() != null
                ? patient.getBirthdate().format(DATE) : "-");
        ctx.setVariable("patientGender", patient != null ? genderLabel(patient.getGender()) : "-");
        ctx.setVariable("patientAge", age(patient != null ? patient.getBirthdate() : null));

        ctx.setVariable("doctorName", doctor != null ? doctor.getName() : "-");
        ctx.setVariable("specialty", doctorProfile != null && doctorProfile.getSpecialty() != null
                ? doctorProfile.getSpecialty() : "-");

        ctx.setVariable("orgName", org != null ? org.getName() : "-");
        ctx.setVariable("orgAddress", org != null && org.getAddress() != null ? org.getAddress() : "-");
        ctx.setVariable("orgPhone", org != null && org.getPhone() != null ? org.getPhone() : "-");
        ctx.setVariable("orgBizNo", org != null ? org.getBizNo() : "-");

        // 진위확인 QR (공개 검증 URL 인코딩)
        String verifyUrl = verificationService.verifyUrl(doc.getId());
        ctx.setVariable("verifyUrl", verifyUrl);
        ctx.setVariable("verifyCode", verificationService.codeFor(doc.getId()));
        ctx.setVariable("qr", QrCodes.pngDataUri(verifyUrl, 140));

        // 본문 상세: JSON 이면 구조화 데이터로, 아니면 일반 텍스트로.
        Map<String, Object> content = parseContent(doc.getContent());
        ctx.setVariable("c", content);
        ctx.setVariable("rawText", content.isEmpty() ? nullToDash(doc.getContent()) : null);

        return ctx;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseContent(String content) {
        if (content == null || content.isBlank()) {
            return Map.of();
        }
        String trimmed = content.strip();
        if (!trimmed.startsWith("{")) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(trimmed, Map.class);
        } catch (Exception e) {
            log.debug("문서 본문 JSON 파싱 실패, 일반 텍스트로 처리: {}", e.getMessage());
            return Map.of();
        }
    }

    private String issueNo(Document doc, LocalDateTime issuedAt) {
        int year = issuedAt != null ? issuedAt.getYear() : LocalDate.now().getYear();
        return String.format("MV-%d-%06d", year, doc.getId());
    }

    private String typeLabel(DocumentType type) {
        return switch (type) {
            case PRESCRIPTION -> "처방전";
            case MEDICAL_RECORD -> "진료내역서";
            case OPINION -> "소견서";
            case CONFIRMATION -> "진료확인서";
            case SUMMARY -> "진료요약";
        };
    }

    private String genderLabel(String gender) {
        if (gender == null) {
            return "-";
        }
        return switch (gender.toUpperCase()) {
            case "M", "MALE" -> "남";
            case "F", "FEMALE" -> "여";
            default -> gender;
        };
    }

    private String age(LocalDate birth) {
        if (birth == null) {
            return "-";
        }
        int years = java.time.Period.between(birth, LocalDate.now()).getYears();
        return years + "세";
    }

    private String nullToDash(String v) {
        return (v == null || v.isBlank()) ? "-" : v;
    }

    /** 템플릿에서 편하게 쓰기 위한 안전한 목록 반환. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> drugsOf(Map<String, Object> content) {
        Object drugs = content.get("drugs");
        return drugs instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }
}
