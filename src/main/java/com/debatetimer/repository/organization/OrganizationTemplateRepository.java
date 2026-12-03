package com.debatetimer.repository.organization;

import com.debatetimer.domain.organization.Language;
import com.debatetimer.entity.organization.OrganizationTemplateEntity;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface OrganizationTemplateRepository extends Repository<OrganizationTemplateEntity, Long> {

    List<OrganizationTemplateEntity> findAllByLanguage(Language language);

    List<OrganizationTemplateEntity> findAllByOrderByIdAsc();

    List<OrganizationTemplateEntity> findAllByOrganization_IdOrderByIdAsc(long organizationId);

    Optional<OrganizationTemplateEntity> findByIdAndOrganization_Id(long id, long organizationId);

    OrganizationTemplateEntity save(OrganizationTemplateEntity entity);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE OrganizationTemplateEntity t
            SET t.language = :language, t.modifiedAt = :modifiedAt
            WHERE t.organization.id = :organizationId
            """)
    void updateLanguageByOrganizationId(@Param("organizationId") long organizationId,
                                        @Param("language") Language language,
                                        @Param("modifiedAt") LocalDateTime modifiedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE OrganizationTemplateEntity t
            SET t.name = :name, t.modifiedAt = :modifiedAt
            WHERE t.id = :id AND t.organization.id = :organizationId
            """)
    int updateName(@Param("organizationId") long organizationId,
                   @Param("id") long id,
                   @Param("name") String name,
                   @Param("modifiedAt") LocalDateTime modifiedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            DELETE FROM OrganizationTemplateEntity t
            WHERE t.id = :id AND t.organization.id = :organizationId
            """)
    int deleteByOrganizationIdAndId(@Param("organizationId") long organizationId, @Param("id") long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM OrganizationTemplateEntity t WHERE t.organization.id = :organizationId")
    void deleteAllByOrganizationId(@Param("organizationId") long organizationId);
}
