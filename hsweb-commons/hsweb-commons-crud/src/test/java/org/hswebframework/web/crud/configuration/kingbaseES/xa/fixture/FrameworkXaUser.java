package org.hswebframework.web.crud.configuration.kingbaseES.xa.fixture;

import lombok.Getter;
import lombok.Setter;
import org.hswebframework.web.api.crud.entity.GenericEntity;
import javax.persistence.Column;
import javax.persistence.Table;

@Getter
@Setter
@Table(name = "fw_xa_user")
public class FrameworkXaUser extends GenericEntity<String> {
    @Column(length = 64)
    private String username;
}
