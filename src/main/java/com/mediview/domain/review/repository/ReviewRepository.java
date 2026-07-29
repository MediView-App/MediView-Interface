package com.mediview.domain.review.repository;

import com.mediview.domain.review.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByAppointmentId(Long appointmentId);

    List<Review> findByDoctorIdOrderByCreatedAtDesc(Long doctorId);

    List<Review> findTop100ByOrderByCreatedAtDesc();

    /**
     * 관리자 리뷰 검색 — 코멘트 부분일치 + 최대 평점 필터(낮은 평점 우선 검토).
     * 작성자 이름은 별도 테이블이라 서버 검색 대상에서 제외한다.
     */
    @Query("""
            select r from Review r
            where (:maxRating is null or r.rating <= :maxRating)
              and (:q is null or (r.comment is not null and lower(r.comment) like lower(concat('%', :q, '%'))))
            """)
    Page<Review> searchForAdmin(@Param("q") String q, @Param("maxRating") Integer maxRating, Pageable pageable);
}
