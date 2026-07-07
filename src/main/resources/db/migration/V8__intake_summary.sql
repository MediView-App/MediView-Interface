-- 사전 문진에 요약/트리아지 컬럼 추가(AI 또는 휴리스틱 요약기 산출물).
alter table if exists tbl_intake_form add column ai_summary TEXT;
alter table if exists tbl_intake_form add column triage varchar(255);
