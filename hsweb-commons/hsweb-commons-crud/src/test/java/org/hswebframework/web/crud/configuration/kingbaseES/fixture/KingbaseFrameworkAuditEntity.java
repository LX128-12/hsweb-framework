package org.hswebframework.web.crud.configuration.kingbaseES.fixture;

import lombok.Getter;
import lombok.Setter;
import org.hswebframework.web.api.crud.entity.GenericEntity;

import javax.persistence.Column;
import javax.persistence.Table;

@Getter
@Setter
@Table(name = "fw_kb_audit")
public class KingbaseFrameworkAuditEntity extends GenericEntity<String> {
    @Column(length = 64)
    private String ownerId;
}
