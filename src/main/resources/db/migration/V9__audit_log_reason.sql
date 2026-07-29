-- V9: 감사 로그에 조치 사유(reason) 전용 컬럼 추가.
-- 반려·정지처럼 되돌리기 어려운 조치의 사유를 metadata JSON 이 아닌 정식 컬럼으로 보관해
-- 조회·검색·표시가 쉬워진다. 기존 행은 사유 없음(NULL)으로 남는다.
alter table tbl_audit_log
    add column reason varchar(500);
