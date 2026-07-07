-- 푸시 알림용 디바이스 토큰(Expo Push Token) 저장 테이블.
create table tbl_push_token (
    created_at datetime(6),
    updated_at datetime(6),
    id         bigint not null auto_increment,
    user_id    bigint not null,
    platform   varchar(255),
    token      varchar(255) not null,
    primary key (id),
    constraint UK_push_token_token unique (token)
) engine=InnoDB;

alter table if exists tbl_push_token
    add constraint FK_push_token_user foreign key (user_id) references tbl_user (id);
