-- 이메일 인증(OTP) 지원: 인증번호 해시 + 시도 횟수(무차별 대입 방지)
alter table if exists tbl_kyc_verification add column code_hash varchar(255);
alter table if exists tbl_kyc_verification add column attempt_count integer not null default 0;
