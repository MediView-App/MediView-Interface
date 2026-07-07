package com.mediview.domain.appointment.event;

/**
 * 특정 의료인의 진료 대기열 상태가 바뀌었음을 알리는 이벤트.
 * (예약 생성, 진료 시작/종료 등) 대기실 WebSocket 핸들러가 구독해 순번을 다시 push 한다.
 */
public record QueueChangedEvent(Long doctorUserId) {
}
