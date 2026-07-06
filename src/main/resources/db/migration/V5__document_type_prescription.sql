-- 처방전/진료내역서 문서 타입 추가.
-- tbl_document.type 은 MariaDB ENUM 컬럼이므로 값 추가에 MODIFY 가 필요하다.
-- Hibernate(ddl-auto=validate)가 기대하는 것과 일치하도록 값을 알파벳 순으로 나열한다.
alter table tbl_document
    modify column type enum ('CONFIRMATION','MEDICAL_RECORD','OPINION','PRESCRIPTION','SUMMARY') not null;
