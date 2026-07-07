package com.mediview.domain.notification.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class PushTokenRequest {

    @NotBlank
    private String token;

    private String platform;
}
