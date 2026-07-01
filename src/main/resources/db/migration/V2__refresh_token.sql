-- V2: 서버측 refresh 토큰 테이블(회수/회전/재사용 탐지)
create table tbl_refresh_token (
    revoked bit not null,
    created_at datetime(6),
    expires_at datetime(6) not null,
    id bigint not null auto_increment,
    updated_at datetime(6),
    user_id bigint not null,
    jti varchar(255) not null,
    primary key (id)
) engine=InnoDB;

alter table if exists tbl_refresh_token add constraint uk_refresh_token_jti unique (jti);
