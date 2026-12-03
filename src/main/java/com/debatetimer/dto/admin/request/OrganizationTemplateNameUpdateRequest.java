package com.debatetimer.dto.admin.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationTemplateNameUpdateRequest(
        @NotBlank @Size(max = 255)
        String name
) {
}
