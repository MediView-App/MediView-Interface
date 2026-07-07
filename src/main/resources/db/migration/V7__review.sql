-- 진료 리뷰(예약당 1건).
create table tbl_review (
    created_at     datetime(6),
    updated_at     datetime(6),
    id             bigint not null auto_increment,
    appointment_id bigint not null,
    patient_id     bigint not null,
    doctor_id      bigint not null,
    rating         integer not null,
    comment        TEXT,
    primary key (id),
    constraint UK_review_appointment unique (appointment_id)
) engine=InnoDB;

alter table if exists tbl_review add constraint FK_review_appointment foreign key (appointment_id) references tbl_appointment (id);
alter table if exists tbl_review add constraint FK_review_patient foreign key (patient_id) references tbl_user (id);
alter table if exists tbl_review add constraint FK_review_doctor foreign key (doctor_id) references tbl_user (id);
