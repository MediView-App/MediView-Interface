package com.mediview.domain.document.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.document.entity.Document;
import com.mediview.domain.document.repository.DocumentRepository;
import com.mediview.domain.enums.DocumentStatus;
import com.mediview.domain.enums.DocumentType;
import com.mediview.domain.enums.UserRole;
import com.mediview.domain.organization.entity.Organization;
import com.mediview.domain.user.entity.User;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.UserPrincipal;
import com.mediview.global.security.access.AccessGuard;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class DocumentServiceImplTest {

    @Mock private DocumentRepository documentRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private UserProfileRepository userProfileRepository;
    @Mock private com.mediview.domain.notification.service.PushDispatchService pushDispatchService;

    private DocumentServiceImpl service;
    private AutoCloseable mocks;

    private static final Long PATIENT_ID = 100L;
    private static final Long DOCTOR_ID = 200L;

    @BeforeEach
    void setUp() {
        mocks = MockitoAnnotations.openMocks(this);
        service = new DocumentServiceImpl(
                documentRepository, appointmentRepository, userProfileRepository, new AccessGuard(),
                pushDispatchService);
        UserPrincipal principal = new UserPrincipal(PATIENT_ID, "p@test.com", UserRole.PATIENT);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void tearDown() throws Exception {
        SecurityContextHolder.clearContext();
        mocks.close();
    }

    private User user(Long id) {
        User u = User.builder().email("u@test.com").role(UserRole.DOCTOR).build();
        u.setId(id);
        return u;
    }

    private Document issuedDoc() {
        Organization org = Organization.builder().name("연세미래의원").build();
        org.setId(9L);
        Appointment appt = Appointment.builder()
                .patient(user(PATIENT_ID)).doctor(user(DOCTOR_ID)).organization(org).build();
        appt.setId(1L);
        Document d = Document.builder()
                .appointment(appt).type(DocumentType.OPINION)
                .status(DocumentStatus.ISSUED).build();
        d.setId(5L);
        return d;
    }

    @Test
    void getMyDocuments_mapsDoctorAndOrgNames() {
        when(documentRepository.findIssuedByPatient(eq(PATIENT_ID), eq(DocumentStatus.ISSUED)))
                .thenReturn(List.of(issuedDoc()));
        when(userProfileRepository.findByUserIdIn(any())).thenReturn(List.of(
                UserProfile.builder().user(user(DOCTOR_ID)).name("김서연").build()));

        var result = service.getMyDocuments();

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getDoctorName()).isEqualTo("김서연");
        assertThat(result.get(0).getOrganizationName()).isEqualTo("연세미래의원");
        assertThat(result.get(0).getStatus()).isEqualTo(DocumentStatus.ISSUED);
    }
}
