package com.jxrisk.app.platform.dict;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.config.PlatformDataSource;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Locale;

/**
 * Three-track dictionary facade reader:
 * <ul>
 *     <li>{@code upms} -> {@code tm_sttc_datadict}</li>
 *     <li>{@code sys} -> {@code sys_datadict_list}</li>
 *     <li>{@code jxu} -> {@code jxu_datadict_list}</li>
 * </ul>
 */
@Repository
public class UnifiedDictRepository {

    public static final String SOURCE_UPMS = "upms";
    public static final String SOURCE_SYS = "sys";
    public static final String SOURCE_JXU = "jxu";

    private static final String UPMS_SQL =
            "SELECT ITEMCODE, CNNAME, ORDERNO, DEFAULTVALUE FROM tm_sttc_datadict "
                    + "WHERE CLSNO = ? AND TM_FLAG = 'E' AND EFFECTFLAG = 'E' ORDER BY ORDERNO";
    private static final String SYS_SQL =
            "SELECT ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE FROM sys_datadict_list "
                    + "WHERE DICT_CODE = ? ORDER BY ORDER_NO";
    private static final String JXU_SQL =
            "SELECT ITEM_CODE, ITEM_VALUE, ORDER_NO, DEFAULT_VALUE FROM jxu_datadict_list "
                    + "WHERE DICT_CODE = ? ORDER BY ORDER_NO";

    private final JdbcTemplate jdbc;

    public UnifiedDictRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<DictItem> findBySource(String source, String code) {
        String normalizedSource = normalizeSource(source);
        String dictCode = code == null ? "" : code.trim();
        return switch (normalizedSource) {
            case SOURCE_UPMS -> List.copyOf(jdbc.query(UPMS_SQL,
                    (rs, rowNum) -> new DictItem(
                            rs.getString("ITEMCODE"),
                            rs.getString("CNNAME"),
                            nullableInt(rs.getObject("ORDERNO")),
                            rs.getString("DEFAULTVALUE")),
                    dictCode));
            case SOURCE_SYS -> List.copyOf(jdbc.query(SYS_SQL,
                    (rs, rowNum) -> new DictItem(
                            rs.getString("ITEM_CODE"),
                            rs.getString("ITEM_VALUE"),
                            nullableInt(rs.getObject("ORDER_NO")),
                            rs.getString("DEFAULT_VALUE")),
                    dictCode));
            case SOURCE_JXU -> List.copyOf(jdbc.query(JXU_SQL,
                    (rs, rowNum) -> new DictItem(
                            rs.getString("ITEM_CODE"),
                            rs.getString("ITEM_VALUE"),
                            nullableInt(rs.getObject("ORDER_NO")),
                            rs.getString("DEFAULT_VALUE")),
                    dictCode));
            default -> throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "不支持的字典来源: " + source);
        };
    }

    public static String normalizeSource(String source) {
        String value = source == null ? "" : source.trim().toLowerCase(Locale.ROOT);
        if (!SOURCE_UPMS.equals(value) && !SOURCE_SYS.equals(value) && !SOURCE_JXU.equals(value)) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "不支持的字典来源: " + source + "，仅支持 upms/sys/jxu");
        }
        return value;
    }

    private static Integer nullableInt(Object value) {
        if (value == null) {
            return null;
        }
        return value instanceof Number number ? number.intValue() : Integer.valueOf(value.toString());
    }

    public record DictItem(String code, String label, Integer orderNo, String defaultValue) {
    }
}
