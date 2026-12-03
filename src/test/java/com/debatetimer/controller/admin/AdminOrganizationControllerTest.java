package com.debatetimer.controller.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import com.debatetimer.controller.BaseControllerTest;
import com.debatetimer.domain.organization.Language;
import com.debatetimer.domain.organization.OrganizationCategory;
import com.debatetimer.dto.admin.response.AdminOrganizationResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationTemplateResponse;
import com.debatetimer.dto.admin.response.AdminOrganizationsResponse;
import com.debatetimer.dto.admin.request.OrganizationCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateCreateRequest;
import com.debatetimer.dto.admin.request.OrganizationTemplateNameUpdateRequest;
import com.debatetimer.dto.admin.request.OrganizationUpdateRequest;
import com.debatetimer.entity.organization.OrganizationEntity;
import com.debatetimer.entity.organization.OrganizationTemplateEntity;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;

class AdminOrganizationControllerTest extends BaseControllerTest {

    private static final String PASSWORD = "test-admin-password";

    @Nested
    class UpdateTemplateName {

        @Test
        void 수정한_템플릿을_반환한다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");
            OrganizationTemplateEntity template = organizationTemplateEntityGenerator.generate(organization, "템플릿");

            AdminOrganizationTemplateResponse response = given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(new OrganizationTemplateNameUpdateRequest("새 이름"))
                    .when().put("/api/admin/organizations/{organizationId}/templates/{templateId}/name",
                            organization.getId(), template.getId())
                    .then().statusCode(HttpStatus.OK.value())
                    .extract().as(AdminOrganizationTemplateResponse.class);

            assertThat(response)
                    .isEqualTo(new AdminOrganizationTemplateResponse(template.getId(), "새 이름", template.getData()));
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 256})
        void 공백뿐이거나_너무_긴_이름은_거부한다(int length) {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");
            OrganizationTemplateEntity template = organizationTemplateEntityGenerator.generate(organization, "템플릿");
            String name = length == 1 ? " " : "가".repeat(length);

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(new OrganizationTemplateNameUpdateRequest(name))
                    .when().put("/api/admin/organizations/{organizationId}/templates/{templateId}/name",
                            organization.getId(), template.getId())
                    .then().statusCode(HttpStatus.BAD_REQUEST.value());
        }

        @Test
        void 다른_단체의_템플릿은_수정할_수_없다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");
            OrganizationEntity other = organizationEntityGenerator.generate("다른 단체", "소속");
            OrganizationTemplateEntity template = organizationTemplateEntityGenerator.generate(organization, "템플릿");

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(new OrganizationTemplateNameUpdateRequest("새 이름"))
                    .when().put("/api/admin/organizations/{organizationId}/templates/{templateId}/name",
                            other.getId(), template.getId())
                    .then().statusCode(HttpStatus.NOT_FOUND.value());
        }
    }

    @Nested
    class DeleteTemplate {

        @Test
        void 단체의_템플릿을_삭제한다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");
            OrganizationTemplateEntity template = organizationTemplateEntityGenerator.generate(organization, "템플릿");

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .when().delete("/api/admin/organizations/{organizationId}/templates/{templateId}",
                            organization.getId(), template.getId())
                    .then().statusCode(HttpStatus.NO_CONTENT.value());
        }
    }

    @Nested
    class DeleteOrganization {

        @Test
        void 템플릿이_없는_단체를_삭제한다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .when().delete("/api/admin/organizations/{organizationId}", organization.getId())
                    .then().statusCode(HttpStatus.NO_CONTENT.value());
        }

        @Test
        void 단체에_템플릿이_있으면_삭제할_수_없다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");
            organizationTemplateEntityGenerator.generate(organization, "템플릿");

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .when().delete("/api/admin/organizations/{organizationId}", organization.getId())
                    .then().statusCode(HttpStatus.CONFLICT.value());
        }

        @Test
        void 단체가_없으면_삭제할_수_없다() {
            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .when().delete("/api/admin/organizations/{organizationId}", 999L)
                    .then().statusCode(HttpStatus.NOT_FOUND.value());
        }

        @Test
        void 어드민_비밀번호가_없으면_삭제할_수_없다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("단체", "소속");

            given()
                    .when().delete("/api/admin/organizations/{organizationId}", organization.getId())
                    .then().statusCode(HttpStatus.UNAUTHORIZED.value());
        }
    }

    @Nested
    class GetOrganizations {

        @Test
        void 어드민_비밀번호가_맞으면_모든_단체와_템플릿을_조회한다() {
            OrganizationEntity korean = organizationEntityGenerator.generate(
                    "한앎", "한양대", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);
            organizationEntityGenerator.generate("english", "hanyang", Language.US_EN);
            organizationTemplateEntityGenerator.generate(korean, "템플릿");

            AdminOrganizationsResponse response = given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .when().get("/api/admin/organizations")
                    .then().statusCode(HttpStatus.OK.value())
                    .extract().as(AdminOrganizationsResponse.class);

            assertAll(
                    () -> assertThat(response.organizations()).hasSize(2),
                    () -> assertThat(response.organizations().get(0).category()).isEqualTo(OrganizationCategory.DEBATE_CLUB),
                    () -> assertThat(response.organizations().get(0).templates()).hasSize(1)
            );
        }

        @Test
        void 어드민_비밀번호가_틀리면_조회할_수_없다() {
            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, "wrong-password")
                    .when().get("/api/admin/organizations")
                    .then().statusCode(HttpStatus.UNAUTHORIZED.value());
        }
    }

    @Nested
    class CreateOrganization {

        @Test
        void 단체를_추가한다() {
            OrganizationCreateRequest request = new OrganizationCreateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);

            AdminOrganizationResponse response = given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when().post("/api/admin/organizations")
                    .then().statusCode(HttpStatus.CREATED.value())
                    .extract().as(AdminOrganizationResponse.class);

            assertAll(
                    () -> assertThat(response.name()).isEqualTo("한앎"),
                    () -> assertThat(response.category()).isEqualTo(OrganizationCategory.DEBATE_CLUB),
                    () -> assertThat(response.templates()).isEmpty()
            );
        }

        @Test
        void 단체_이름이_비어_있으면_추가할_수_없다() {
            OrganizationCreateRequest request = new OrganizationCreateRequest(
                    " ", "한양대", "/icon.png", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when().post("/api/admin/organizations")
                    .then().statusCode(HttpStatus.BAD_REQUEST.value());
        }

        @Test
        void 분류가_없으면_추가할_수_없다() {
            OrganizationCreateRequest request = new OrganizationCreateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, null);

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when().post("/api/admin/organizations")
                    .then().statusCode(HttpStatus.BAD_REQUEST.value());
        }

        @Test
        void 어드민_비밀번호가_없으면_추가할_수_없다() {
            OrganizationCreateRequest request = new OrganizationCreateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);

            given()
                    .contentType(ContentType.JSON)
                    .body(request)
                    .when().post("/api/admin/organizations")
                    .then().statusCode(HttpStatus.UNAUTHORIZED.value());
        }
    }

    @Nested
    class UpdateOrganization {

        @Test
        void 단체의_모든_항목을_수정한다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("한앎", "한양대");
            OrganizationUpdateRequest request = new OrganizationUpdateRequest(
                    "hanalm", "hanyang", "/new-icon.png", Language.US_EN, OrganizationCategory.TOURNAMENT);

            AdminOrganizationResponse response = given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", organization.getId())
                    .body(request)
                    .when().put("/api/admin/organizations/{organizationId}")
                    .then().statusCode(HttpStatus.OK.value())
                    .extract().as(AdminOrganizationResponse.class);

            assertAll(
                    () -> assertThat(response.id()).isEqualTo(organization.getId()),
                    () -> assertThat(response.name()).isEqualTo("hanalm"),
                    () -> assertThat(response.affiliation()).isEqualTo("hanyang"),
                    () -> assertThat(response.iconPath()).isEqualTo("/new-icon.png"),
                    () -> assertThat(response.language()).isEqualTo(Language.US_EN),
                    () -> assertThat(response.category()).isEqualTo(OrganizationCategory.TOURNAMENT)
            );
        }

        @Test
        void 분류가_없으면_수정할_수_없다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("한앎", "한양대");
            OrganizationUpdateRequest request = new OrganizationUpdateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, null);

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", organization.getId())
                    .body(request)
                    .when().put("/api/admin/organizations/{organizationId}")
                    .then().statusCode(HttpStatus.BAD_REQUEST.value());
        }

        @Test
        void 단체가_없으면_수정할_수_없다() {
            OrganizationUpdateRequest request = new OrganizationUpdateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", 999L)
                    .body(request)
                    .when().put("/api/admin/organizations/{organizationId}")
                    .then().statusCode(HttpStatus.NOT_FOUND.value());
        }

        @Test
        void 어드민_비밀번호가_없으면_수정할_수_없다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("한앎", "한양대");
            OrganizationUpdateRequest request = new OrganizationUpdateRequest(
                    "한앎", "한양대", "/icon.png", Language.KO_KR, OrganizationCategory.DEBATE_CLUB);

            given()
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", organization.getId())
                    .body(request)
                    .when().put("/api/admin/organizations/{organizationId}")
                    .then().statusCode(HttpStatus.UNAUTHORIZED.value());
        }
    }

    @Nested
    class CreateTemplate {

        @Test
        void 단체에_템플릿을_추가한다() {
            OrganizationEntity organization = organizationEntityGenerator.generate("한앎", "한양대");
            OrganizationTemplateCreateRequest request = new OrganizationTemplateCreateRequest("템플릿", "data");

            AdminOrganizationTemplateResponse response = given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", organization.getId())
                    .body(request)
                    .when().post("/api/admin/organizations/{organizationId}/templates")
                    .then().statusCode(HttpStatus.CREATED.value())
                    .extract().as(AdminOrganizationTemplateResponse.class);

            assertThat(response.name()).isEqualTo("템플릿");
        }

        @Test
        void 단체가_없으면_추가할_수_없다() {
            OrganizationTemplateCreateRequest request = new OrganizationTemplateCreateRequest("템플릿", "data");

            given()
                    .header(AdminAuthInterceptor.ADMIN_PASSWORD_HEADER, PASSWORD)
                    .contentType(ContentType.JSON)
                    .pathParam("organizationId", 999)
                    .body(request)
                    .when().post("/api/admin/organizations/{organizationId}/templates")
                    .then().statusCode(HttpStatus.NOT_FOUND.value());
        }
    }
}
