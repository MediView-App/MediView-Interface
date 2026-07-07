package com.mediview.domain.document.service;

import com.mediview.domain.document.entity.Document;
import com.mediview.domain.document.repository.DocumentRepository;
import com.mediview.domain.enums.DocumentStatus;
import com.mediview.domain.enums.DocumentType;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

/**
 * 발급 문서의 진위확인. 문서 ID 에 대해 서버 시크릿으로 HMAC 코드를 생성하고,
 * 공개 검증 시 재계산해 대조한다(별도 컬럼 없이 위조 불가한 검증 코드 제공).
 */
@Slf4j
@Service
@Transactional(readOnly = true)
public class DocumentVerificationService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final DocumentRepository documentRepository;
    private final UserProfileRepository userProfileRepository;
    private final byte[] secret;
    private final String publicBaseUrl;

    public DocumentVerificationService(
            DocumentRepository documentRepository,
            UserProfileRepository userProfileRepository,
            @Value("${app.document.verify-secret:mediview-dev-verify-secret}") String verifySecret,
            @Value("${app.public-base-url:https://app.mediview.example.com}") String publicBaseUrl) {
        this.documentRepository = documentRepository;
        this.userProfileRepository = userProfileRepository;
        this.secret = verifySecret.getBytes(StandardCharsets.UTF_8);
        this.publicBaseUrl = publicBaseUrl;
    }

    /** 문서 ID 에 대한 검증 코드(위조 방지). */
    public String codeFor(Long documentId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal(("DOC:" + documentId).getBytes(StandardCharsets.UTF_8));
            // 앞 10바이트(20 hex) 만 사용해 QR 을 가볍게 유지한다.
            return HexFormat.of().formatHex(digest).substring(0, 20);
        } catch (Exception e) {
            throw new IllegalStateException("검증 코드 생성 실패", e);
        }
    }

    /** QR 에 인코딩할 공개 검증 URL. */
    public String verifyUrl(Long documentId) {
        return publicBaseUrl + "/verify?doc=" + documentId + "&code=" + codeFor(documentId);
    }

    /** 공개 검증. 인증 없이 호출되며 민감정보는 노출하지 않는다(환자명 마스킹). */
    public VerificationResult verify(Long documentId, String code) {
        if (documentId == null || code == null || !code.equals(codeFor(documentId))) {
            return VerificationResult.invalid();
        }
        Document doc = documentRepository.findById(documentId).orElse(null);
        if (doc == null || doc.getStatus() != DocumentStatus.ISSUED) {
            return VerificationResult.invalid();
        }

        UserProfile patient = userProfileRepository
                .findByUserId(doc.getAppointment().getPatient().getId()).orElse(null);
        UserProfile doctor = userProfileRepository
                .findByUserId(doc.getAppointment().getDoctor().getId()).orElse(null);

        return VerificationResult.builder()
                .valid(true)
                .type(doc.getType())
                .typeLabel(typeLabel(doc.getType()))
                .issuedAt(doc.getIssuedAt() != null ? doc.getIssuedAt().format(DATE_TIME) : null)
                .orgName(doc.getAppointment().getOrganization().getName())
                .doctorName(doctor != null ? doctor.getName() : null)
                .patientName(mask(patient != null ? patient.getName() : null))
                .build();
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

    /** 홍길동 → 홍*동 */
    private String mask(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        if (name.length() <= 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }

    @Data
    @Builder
    public static class VerificationResult {
        private boolean valid;
        private DocumentType type;
        private String typeLabel;
        private String issuedAt;
        private String orgName;
        private String doctorName;
        private String patientName;

        static VerificationResult invalid() {
            return VerificationResult.builder().valid(false).build();
        }
    }
}
