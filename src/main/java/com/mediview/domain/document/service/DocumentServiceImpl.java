package com.mediview.domain.document.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.document.dto.DocumentCreateRequest;
import com.mediview.domain.document.dto.DocumentResponse;
import com.mediview.domain.document.dto.DocumentUpdateRequest;
import com.mediview.domain.document.dto.MyDocumentResponse;
import com.mediview.domain.document.entity.Document;
import com.mediview.domain.document.repository.DocumentRepository;
import com.mediview.domain.enums.DocumentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.SecurityUtils;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DocumentServiceImpl implements DocumentService {

    private final DocumentRepository documentRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccessGuard accessGuard;
    private final com.mediview.domain.notification.service.PushDispatchService pushDispatchService;

    @Override
    @Transactional
    public DocumentResponse createDocument(DocumentCreateRequest request) {
        Appointment appointment = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new NotFoundException("Appointment not found"));

        // 진단서/소견서 작성은 담당 의료인만 가능하다.
        accessGuard.assertAppointmentDoctor(appointment);

        Document doc = Document.builder()
                .appointment(appointment)
                .type(request.getType())
                .content(request.getContent())
                .status(DocumentStatus.DRAFT)
                .build();
        documentRepository.save(doc);

        return toResponse(doc);
    }

    @Override
    @Transactional
    public DocumentResponse updateDocument(Long id, DocumentUpdateRequest request) {
        Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Document not found: " + id));

        accessGuard.assertAppointmentDoctor(doc.getAppointment());

        if (doc.getStatus() == DocumentStatus.ISSUED) {
            throw new BadRequestException("Cannot update issued document");
        }

        if (request.getContent() != null) {
            doc.setContent(request.getContent());
        }
        documentRepository.save(doc);

        return toResponse(doc);
    }

    @Override
    @Transactional
    public DocumentResponse approveDocument(Long id) {
        Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Document not found: " + id));

        accessGuard.assertAppointmentDoctor(doc.getAppointment());

        if (doc.getStatus() != DocumentStatus.DRAFT && doc.getStatus() != DocumentStatus.APPROVED) {
            throw new BadRequestException("Document cannot be approved in current status");
        }

        doc.setStatus(DocumentStatus.ISSUED);
        doc.setIssuedAt(LocalDateTime.now());
        documentRepository.save(doc);

        // 환자에게 문서 발급 알림(인앱 + 푸시).
        Long patientId = doc.getAppointment().getPatient().getId();
        pushDispatchService.notify(
                patientId,
                "새 의료 문서가 발급되었어요",
                documentTypeLabel(doc.getType()) + "가 발급되었습니다. 서류함에서 확인·다운로드하세요.",
                java.util.Map.of("documentId", doc.getId(), "type", doc.getType().name()));

        return toResponse(doc);
    }

    private String documentTypeLabel(com.mediview.domain.enums.DocumentType type) {
        return switch (type) {
            case PRESCRIPTION -> "처방전";
            case MEDICAL_RECORD -> "진료내역서";
            case OPINION -> "소견서";
            case CONFIRMATION -> "진료확인서";
            case SUMMARY -> "진료요약";
        };
    }

    @Override
    public DocumentResponse getDocument(Long id) {
        Document doc = documentRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Document not found: " + id));
        // 열람은 진료 참여자(환자/담당의)만 가능하다.
        accessGuard.assertAppointmentParticipant(doc.getAppointment());
        return toResponse(doc);
    }

    @Override
    public List<MyDocumentResponse> getMyDocuments() {
        Long userId = SecurityUtils.getCurrentUserId();
        List<Document> docs = documentRepository.findIssuedByPatient(userId, DocumentStatus.ISSUED);

        // 담당의 이름은 UserProfile 에서 배치 조회(N+1 방지)
        List<Long> doctorUserIds = docs.stream()
                .map(d -> d.getAppointment().getDoctor().getId())
                .distinct()
                .toList();
        Map<Long, String> nameByUserId = userProfileRepository.findByUserIdIn(doctorUserIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        return docs.stream()
                .map(d -> MyDocumentResponse.builder()
                        .id(d.getId())
                        .type(d.getType())
                        .status(d.getStatus())
                        .doctorName(nameByUserId.get(d.getAppointment().getDoctor().getId()))
                        .organizationName(d.getAppointment().getOrganization().getName())
                        .issuedAt(d.getIssuedAt())
                        .build())
                .toList();
    }

    private DocumentResponse toResponse(Document doc) {
        return DocumentResponse.builder()
                .id(doc.getId())
                .appointmentId(doc.getAppointment().getId())
                .type(doc.getType())
                .content(doc.getContent())
                .status(doc.getStatus())
                .issuedAt(doc.getIssuedAt())
                .createdAt(doc.getCreatedAt())
                .build();
    }
}
