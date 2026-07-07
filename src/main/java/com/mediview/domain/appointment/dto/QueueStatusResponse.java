package com.mediview.domain.appointment.dto;

import com.mediview.domain.enums.AppointmentStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class QueueStatusResponse {

    private Long appointmentId;
    private AppointmentStatus status;
    /** 내 앞 대기 인원. 0 = 내 차례(진료 중), -1 = 종료/취소. */
    private int position;
}
