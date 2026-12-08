package com.debatetimer.domain.organization;

import lombok.Getter;

@Getter
public class OrganizationTemplate {

    public static final int MAX_NAME_LENGTH = 255;
    public static final int MAX_DATA_LENGTH = 8191;

    private final Long id;
    private final String name;
    private final String data;

    public OrganizationTemplate(Long id, String name, String data) {
        this.id = id;
        this.name = name;
        this.data = data;
    }

    public OrganizationTemplate(String name, String data) {
        this(null, name, data);
    }
}
