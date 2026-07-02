-- V3: 의사 면허 검증 상태 컬럼 추가(기존 행은 PENDING 으로 초기화)
alter table tbl_doctor_profile
    add column verification_status varchar(255) not null default 'PENDING';
