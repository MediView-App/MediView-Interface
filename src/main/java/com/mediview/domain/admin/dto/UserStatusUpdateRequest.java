package com.mediview.domain.admin.dto;

import com.mediview.domain.enums.UserStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UserStatusUpdateRequest {

    @NotNull
    private UserStatus status;
}
