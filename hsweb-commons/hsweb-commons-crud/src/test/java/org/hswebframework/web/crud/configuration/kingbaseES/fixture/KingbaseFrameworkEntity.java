package org.hswebframework.web.crud.configuration.kingbaseES.fixture;

import lombok.Getter;
import lombok.Setter;
import org.hswebframework.ezorm.rdb.mapping.annotation.ColumnType;
import org.hswebframework.ezorm.rdb.mapping.annotation.DefaultValue;
import org.hswebframework.ezorm.rdb.mapping.annotation.EnumCodec;
import org.hswebframework.ezorm.rdb.mapping.annotation.JsonCodec;
import org.hswebframework.web.api.crud.entity.ExtendableEntity;

import javax.persistence.Column;
import javax.persistence.Index;
import javax.persistence.Table;
import java.math.BigDecimal;
import java.sql.JDBCType;
import java.util.Date;
import java.util.List;

/** Only scanned by the opt-in Kingbase framework integration application. */
@Getter
@Setter
@Table(name = "fw_kb_entity", indexes = {
    @Index(name = "uk_fw_kb_code", columnList = "code", unique = true),
    @Index(name = "idx_fw_kb_name", columnList = "name")
})
public class KingbaseFrameworkEntity extends ExtendableEntity<String> {
    @Column(length = 32, nullable = false)
    private String name;

    @Column(length = 64, nullable = false)
    private String code;

    @Column
    @DefaultValue("7")
    private Integer priority;

    @Column
    private Date createdAt;

    @Column
    private Boolean enabled;

    @Column
    private Long amount;

    @Column
    private Double ratio;

    @Column(precision = 12, scale = 2)
    private BigDecimal price;

    @Column
    @ColumnType(javaType = String.class)
    private State state;

    @Column
    @ColumnType(javaType = Long.class, jdbcType = JDBCType.BIGINT)
    @EnumCodec(toMask = true)
    private State[] states;

    @Column
    @ColumnType(jdbcType = JDBCType.LONGNVARCHAR)
    @JsonCodec
    private List<String> tags;

    public enum State { enabled, disabled, warn }
}
