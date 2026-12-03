package com.debatetimer.dto.admin.request;

import com.debatetimer.domain.organization.OrganizationTemplate;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationTemplateCreateRequest(
        @NotBlank @Size(max = OrganizationTemplate.MAX_NAME_LENGTH)
        String name,

        @NotBlank @Size(max = OrganizationTemplate.MAX_DATA_LENGTH)
        String data
) {

    public OrganizationTemplate toTemplate() {
        return new OrganizationTemplate(name, data);
    }
}
