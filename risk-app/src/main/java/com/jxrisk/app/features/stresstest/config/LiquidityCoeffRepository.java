package com.jxrisk.app.features.stresstest.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * MySQL repository for {@code st_liquidity_coeff}. All columns are mapped explicitly and
 * deletion is logical ({@code deleted = 1}).
 */
@Repository
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class LiquidityCoeffRepository {

    public static final String TABLE = "st_liquidity_coeff";

    private static final String SELECT_COLUMNS =
            "id, asset_class, term_bucket, conversion_coeff, redemption_shock_rate, effective_date, "
                    + "created_by, created_at, updated_by, updated_at, deleted";

    private final JdbcTemplate jdbc;

    public LiquidityCoeffRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<LiquidityCoeffRow> findAll() {
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE deleted = 0 ORDER BY id",
                (rs, rowNum) -> mapRow(rs)));
    }

    public LiquidityCoeffRow findById(long id) {
        List<LiquidityCoeffRow> rows = jdbc.query(
                "SELECT " + SELECT_COLUMNS + " FROM " + TABLE
                        + " WHERE id = ? AND deleted = 0",
                (rs, rowNum) -> mapRow(rs), id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    public long insert(LiquidityCoeffRow row) {
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO " + TABLE + " (asset_class, term_bucket, conversion_coeff, "
                            + "redemption_shock_rate, effective_date, created_by, created_at, "
                            + "updated_by, updated_at, deleted) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    new String[]{"id"});
            ps.setString(1, row.assetClass());
            ps.setString(2, row.termBucket());
            ps.setBigDecimal(3, row.conversionCoeff());
            ps.setBigDecimal(4, row.redemptionShockRate());
            ps.setDate(5, Date.valueOf(row.effectiveDate()));
            ps.setString(6, row.createdBy());
            ps.setTimestamp(7, Timestamp.valueOf(row.createdAt()));
            ps.setString(8, row.updatedBy());
            ps.setTimestamp(9, Timestamp.valueOf(row.updatedAt()));
            ps.setInt(10, row.deleted());
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            throw new IllegalStateException("Failed to obtain generated id for st_liquidity_coeff");
        }
        return key.longValue();
    }

    public int update(LiquidityCoeffRow row) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET asset_class = ?, term_bucket = ?, conversion_coeff = ?, "
                        + "redemption_shock_rate = ?, effective_date = ?, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                row.assetClass(), row.termBucket(), row.conversionCoeff(),
                row.redemptionShockRate(), Date.valueOf(row.effectiveDate()),
                row.updatedBy(), Timestamp.valueOf(row.updatedAt()), row.id());
    }

    public int softDelete(long id, String operator, LocalDateTime now) {
        return jdbc.update(
                "UPDATE " + TABLE + " SET deleted = 1, updated_by = ?, updated_at = ? "
                        + "WHERE id = ? AND deleted = 0",
                operator, Timestamp.valueOf(now), id);
    }

    private static LiquidityCoeffRow mapRow(ResultSet rs) throws SQLException {
        Date effectiveDate = rs.getDate("effective_date");
        return new LiquidityCoeffRow(
                rs.getLong("id"),
                rs.getString("asset_class"),
                rs.getString("term_bucket"),
                rs.getBigDecimal("conversion_coeff"),
                rs.getBigDecimal("redemption_shock_rate"),
                effectiveDate == null ? null : effectiveDate.toLocalDate(),
                rs.getString("created_by"),
                dateTime(rs, "created_at"),
                rs.getString("updated_by"),
                dateTime(rs, "updated_at"),
                rs.getInt("deleted"));
    }

    private static LocalDateTime dateTime(ResultSet rs, String column) throws SQLException {
        Timestamp ts = rs.getTimestamp(column);
        return ts == null ? null : ts.toLocalDateTime();
    }

    public record LiquidityCoeffRow(
            Long id,
            String assetClass,
            String termBucket,
            BigDecimal conversionCoeff,
            BigDecimal redemptionShockRate,
            LocalDate effectiveDate,
            String createdBy,
            LocalDateTime createdAt,
            String updatedBy,
            LocalDateTime updatedAt,
            int deleted) {

        public LiquidityCoeffRow withId(long newId) {
            return new LiquidityCoeffRow(newId, assetClass, termBucket, conversionCoeff,
                    redemptionShockRate, effectiveDate, createdBy, createdAt, updatedBy,
                    updatedAt, deleted);
        }
    }
}
