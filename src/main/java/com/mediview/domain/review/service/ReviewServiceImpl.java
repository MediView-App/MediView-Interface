package com.mediview.domain.review.service;

import com.mediview.domain.appointment.entity.Appointment;
import com.mediview.domain.appointment.repository.AppointmentRepository;
import com.mediview.domain.enums.AppointmentStatus;
import com.mediview.domain.exception.BadRequestException;
import com.mediview.domain.exception.NotFoundException;
import com.mediview.domain.review.dto.AdminReviewResponse;
import com.mediview.domain.review.dto.DoctorReviewSummary;
import com.mediview.domain.review.dto.ReviewCreateRequest;
import com.mediview.domain.review.dto.ReviewResponse;
import com.mediview.domain.review.entity.Review;
import com.mediview.domain.review.repository.ReviewRepository;
import com.mediview.domain.user.entity.UserProfile;
import com.mediview.domain.user.repository.UserProfileRepository;
import com.mediview.global.security.access.AccessGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {

    private final ReviewRepository reviewRepository;
    private final AppointmentRepository appointmentRepository;
    private final UserProfileRepository userProfileRepository;
    private final AccessGuard accessGuard;

    @Override
    @Transactional
    public ReviewResponse create(ReviewCreateRequest request) {
        Appointment appointment = appointmentRepository.findById(request.getAppointmentId())
                .orElseThrow(() -> new NotFoundException("Appointment not found"));

        // 본인(환자)의, 완료된 진료에 대해서만 1회 리뷰를 남길 수 있다.
        accessGuard.assertOwner(appointment.getPatient().getId());
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new BadRequestException("완료된 진료에만 리뷰를 남길 수 있습니다.");
        }
        if (reviewRepository.existsByAppointmentId(appointment.getId())) {
            throw new BadRequestException("이미 리뷰를 남긴 진료입니다.");
        }

        Review review = Review.builder()
                .appointment(appointment)
                .patient(appointment.getPatient())
                .doctor(appointment.getDoctor())
                .rating(request.getRating())
                .comment(request.getComment())
                .build();
        reviewRepository.save(review);

        String name = userProfileRepository.findByUserId(appointment.getPatient().getId())
                .map(UserProfile::getName).orElse(null);
        return toResponse(review, mask(name));
    }

    @Override
    public DoctorReviewSummary getDoctorReviews(Long doctorUserId) {
        List<Review> reviews = reviewRepository.findByDoctorIdOrderByCreatedAtDesc(doctorUserId);
        double average = reviews.stream().mapToInt(Review::getRating).average().orElse(0);

        List<Long> patientIds = reviews.stream().map(r -> r.getPatient().getId()).distinct().toList();
        Map<Long, String> nameByUserId = patientIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(patientIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        List<ReviewResponse> items = reviews.stream()
                .map(r -> toResponse(r, mask(nameByUserId.get(r.getPatient().getId()))))
                .toList();

        return DoctorReviewSummary.builder()
                .average(Math.round(average * 10.0) / 10.0)
                .count(reviews.size())
                .reviews(items)
                .build();
    }

    @Override
    public List<AdminReviewResponse> getRecentReviews() {
        return toAdminResponses(reviewRepository.findTop100ByOrderByCreatedAtDesc());
    }

    @Override
    public Page<AdminReviewResponse> getReviews(String q, Integer maxRating, Pageable pageable) {
        String kw = (q != null && !q.isBlank()) ? q.trim() : null;
        Integer max = (maxRating != null && maxRating >= 1 && maxRating <= 5) ? maxRating : null;
        Page<Review> page = reviewRepository.searchForAdmin(kw, max, pageable);
        return new PageImpl<>(toAdminResponses(page.getContent()), pageable, page.getTotalElements());
    }

    /** 리뷰 목록을 관리자 응답으로 변환(작성자 이름 배치 조회 + 환자명 마스킹). */
    private List<AdminReviewResponse> toAdminResponses(List<Review> reviews) {
        List<Long> userIds = reviews.stream()
                .flatMap(r -> java.util.stream.Stream.of(r.getPatient().getId(), r.getDoctor().getId()))
                .distinct().toList();
        Map<Long, String> nameByUserId = userIds.isEmpty() ? Map.of()
                : userProfileRepository.findByUserIdIn(userIds).stream()
                .collect(Collectors.toMap(up -> up.getUser().getId(), UserProfile::getName, (a, b) -> a));

        return reviews.stream()
                .map(r -> AdminReviewResponse.builder()
                        .id(r.getId())
                        .rating(r.getRating())
                        .comment(r.getComment())
                        .doctorName(nameByUserId.get(r.getDoctor().getId()))
                        .patientName(mask(nameByUserId.get(r.getPatient().getId())))
                        .createdAt(r.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public void deleteReview(Long id) {
        Review review = reviewRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Review not found: " + id));
        reviewRepository.delete(review);
    }

    private ReviewResponse toResponse(Review r, String patientName) {
        return ReviewResponse.builder()
                .id(r.getId())
                .rating(r.getRating())
                .comment(r.getComment())
                .patientName(patientName)
                .createdAt(r.getCreatedAt())
                .build();
    }

    private String mask(String name) {
        if (name == null || name.isBlank()) {
            return "익명";
        }
        if (name.length() <= 2) {
            return name.charAt(0) + "*";
        }
        return name.charAt(0) + "*".repeat(name.length() - 2) + name.charAt(name.length() - 1);
    }
}
