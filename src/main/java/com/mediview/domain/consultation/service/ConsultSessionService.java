package com.mediview.domain.consultation.service;

import com.mediview.domain.consultation.dto.ConsultMessageResponse;
import com.mediview.domain.consultation.dto.ConsultSessionCreateRequest;
import com.mediview.domain.consultation.dto.ConsultSessionResponse;
import com.mediview.domain.enums.ConsultChannel;

import java.util.List;

public interface ConsultSessionService {

    ConsultSessionResponse createSession(ConsultSessionCreateRequest request);

    ConsultSessionResponse getSession(Long id);

    ConsultSessionResponse endSession(Long id);

    /** 예약에 대한 상담 세션을 조회하거나 없으면 생성한다(채팅/영상 진입용). */
    ConsultSessionResponse getOrCreateByAppointment(Long appointmentId, ConsultChannel channel);

    /** 세션의 채팅 이력을 시간순으로 반환한다(참여자만). */
    List<ConsultMessageResponse> getMessages(Long sessionId);
}
