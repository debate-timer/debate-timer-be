package com.debatetimer.controller.admin;

import com.debatetimer.dto.admin.response.AdminOrganizationResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationTemplateResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationsResponse;
import com.debatetimer.dto.admin.request.OrganizationCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateNameUpdateRequest;
import com.debatetimer.dto.admin.request.OrganizationUpdateRequest;
import com.debatetimer.service.admin.AdminOrganizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AdminOrganizationController {

    private final AdminOrganizationService adminOrganizationService;

    @GetMapping("/api/admin/organizations")
    @ResponseStatus(HttpStatus.OK)
    public AdminOrganizationsResponse getOrganizations() {
        return adminOrganizationService.findAll();
    }

    @PostMapping("/api/admin/organizations")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminOrganizationResponse createOrganization(
            @Valid @RequestBody OrganizationCreateRequest request
    ) {
        return adminOrganizationService.create(request);
    }

    @PutMapping("/api/admin/organizations/{organizationId}")
    @ResponseStatus(HttpStatus.OK)
    public AdminOrganizationResponse updateOrganization(
            @PathVariable long organizationId,
            @Valid @RequestBody OrganizationUpdateRequest request
    ) {
        return adminOrganizationService.update(organizationId, request);
    }

    @PostMapping("/api/admin/organizations/{organizationId}/templates")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminOrganizationTemplateResponse createTemplate(
            @PathVariable long organizationId,
            @Valid @RequestBody OrganizationTemplateCreateRequest request
    ) {
        return adminOrganizationService.createTemplate(organizationId, request);
    }

    @PutMapping("/api/admin/organizations/{organizationId}/templates/{templateId}/name")
    @ResponseStatus(HttpStatus.OK)
    public AdminOrganizationTemplateResponse updateTemplateName(
            @PathVariable long organizationId,
            @PathVariable long templateId,
            @Valid @RequestBody OrganizationTemplateNameUpdateRequest request
    ) {
        return adminOrganizationService.updateTemplateName(organizationId, templateId, request);
    }

    @DeleteMapping("/api/admin/organizations/{organizationId}/templates/{templateId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTemplate(@PathVariable long organizationId, @PathVariable long templateId) {
        adminOrganizationService.deleteTemplate(organizationId, templateId);
    }

    @DeleteMapping("/api/admin/organizations/{organizationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOrganization(@PathVariable long organizationId) {
        adminOrganizationService.delete(organizationId);
    }
}
