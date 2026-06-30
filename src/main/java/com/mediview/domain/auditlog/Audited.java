package com.mediview.domain.auditlog;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 민감 리소스 접근/변경을 감사 로그로 남기도록 표시하는 애너테이션.
 *
 * 의료정보 접근 이력 보관은 법적 의무이므로, 환자 식별정보·진료기록·결제·KYC 등
 * 민감 작업을 수행하는 컨트롤러/서비스 메서드에 부착한다.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Audited {

    /** 수행 동작 (예: "READ_APPOINTMENT", "VERIFY_KYC", "CONFIRM_PAYMENT") */
    String action();

    /** 대상 리소스 타입 (예: "Appointment", "Payment") */
    String targetType() default "";
}
