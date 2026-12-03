package com.debatetimer.service.admin;

import com.debatetimer.domainrepository.organization.OrganizationDomainRepository;
import com.debatetimer.dto.admin.response.AdminOrganizationResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationTemplateResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationsResponse;
import com.debatetimer.dto.admin.request.OrganizationCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateNameUpdateRequest;
import com.debatetimer.dto.admin.request.OrganizationUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminOrganizationService {

    private final OrganizationDomainRepository organizationDomainRepository;

    public AdminOrganizationsResponse findAll() {
        return AdminOrganizationsResponse.from(organizationDomainRepository.findAll());
    }

    public AdminOrganizationResponse create(OrganizationCreateRequest request) {
        return new AdminOrganizationResponse(organizationDomainRepository.create(request.toOrganization()));
    }

    public AdminOrganizationResponse update(long organizationId, OrganizationUpdateRequest request) {
        return new AdminOrganizationResponse(
                organizationDomainRepository.update(organizationId, request.toOrganization()));
    }

    public AdminOrganizationTemplateResponse createTemplate(long organizationId,
                                                            OrganizationTemplateCreateRequest request) {
        return new AdminOrganizationTemplateResponse(
                organizationDomainRepository.createTemplate(organizationId, request.toTemplate()));
    }

    public AdminOrganizationTemplateResponse updateTemplateName(long organizationId, long templateId,
                                                                 OrganizationTemplateNameUpdateRequest request) {
        return new AdminOrganizationTemplateResponse(
                organizationDomainRepository.updateTemplateName(organizationId, templateId, request.name()));
    }

    public void deleteTemplate(long organizationId, long templateId) {
        organizationDomainRepository.deleteTemplate(organizationId, templateId);
    }

    public void delete(long organizationId) {
        organizationDomainRepository.delete(organizationId);
    }
}
