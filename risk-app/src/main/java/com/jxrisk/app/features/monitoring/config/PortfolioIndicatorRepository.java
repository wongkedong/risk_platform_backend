package com.jxrisk.app.features.monitoring.config;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL repository for portfolio monitoring points and portfolio packages:
 * {@code li_portfolio_indicator}, {@code li_portfolio_package} and
 * {@code li_portfolio_package_dtl}.
 */
@Repository
@ConditionalOnProperty(name = "features.monitoring.enabled", havingValue = "true", matchIfMissing = true)
public class PortfolioIndicatorRepository {

    public static final String TABLE_PORTFOLIO_INDICATOR = "li_portfolio_indicator";
    public static final String TABLE_PACKAGE = "li_portfolio_package";
    public static final String TABLE_PACKAGE_DTL = "li_portfolio_package_dtl";

    private static final String SELECT_PORTFOLIO_INDICATOR =
            "PORTFOLIO_ID, IND_ID, PORTFOLIO_LEVEL, START_DATE, END_DATE, CREATE_USER, CREATE_DEPT, "
                    + "CREATE_TIME, UPDATE_USER, UPDATE_TIME, CAPITAL_SOURCE, INPUT_TYPE";
    private static final String SELECT_PACKAGE =
            "PTL_BAG_ID, PTL_BAG_NAME, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME";
    private static final String SELECT_PACKAGE_DTL =
            "PTL_BAG_ID, PORTFOLIO_ID, CREATE_USER, CREATE_DEPT, CREATE_TIME, UPDATE_USER, UPDATE_TIME, INPUT_TYPE";

    private final JdbcTemplate jdbc;

    public PortfolioIndicatorRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<PortfolioIndicatorRow> findPortfolioIndicators(String portfolioId, String indId) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_PORTFOLIO_INDICATOR + " FROM "
                + TABLE_PORTFOLIO_INDICATOR + " WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (portfolioId != null && !portfolioId.isBlank()) {
            sql.append(" AND PORTFOLIO_ID = ?");
            args.add(portfolioId.trim());
        }
        if (indId != null && !indId.isBlank()) {
            sql.append(" AND IND_ID = ?");
            args.add(indId.trim());
        }
        sql.append(" ORDER BY PORTFOLIO_ID, IND_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapPortfolioIndicator(rs), args.toArray()));
    }

    public PortfolioIndicatorRow findPortfolioIndicator(String portfolioId, String indId) {
        if (portfolioId == null || portfolioId.isBlank() || indId == null || indId.isBlank()) {
            return null;
        }
        List<PortfolioIndicatorRow> rows = jdbc.query(
                "SELECT " + SELECT_PORTFOLIO_INDICATOR + " FROM " + TABLE_PORTFOLIO_INDICATOR
                        + " WHERE PORTFOLIO_ID = ? AND IND_ID = ?",
                (rs, rowNum) -> mapPortfolioIndicator(rs), portfolioId.trim(), indId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public boolean existsByPortfolioId(String portfolioId) {
        if (portfolioId == null || portfolioId.isBlank()) {
            return false;
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_PORTFOLIO_INDICATOR + " WHERE PORTFOLIO_ID = ?",
                Long.class, portfolioId.trim());
        return count != null && count > 0L;
    }

    public boolean existsByIndId(String indId) {
        if (indId == null || indId.isBlank()) {
            return false;
        }
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM " + TABLE_PORTFOLIO_INDICATOR + " WHERE IND_ID = ?",
                Long.class, indId.trim());
        return count != null && count > 0L;
    }

    public void insertPortfolioIndicator(PortfolioIndicatorRow r) {
        String sql = "INSERT INTO " + TABLE_PORTFOLIO_INDICATOR + " (" + SELECT_PORTFOLIO_INDICATOR
                + ") VALUES (?,?,?,?,?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.portfolioId(), r.indId(), r.portfolioLevel(),
                IndicatorRepository.timestamp(r.startDate()), IndicatorRepository.timestamp(r.endDate()),
                r.createUser(), r.createDept(), IndicatorRepository.timestamp(r.createTime()),
                r.updateUser(), IndicatorRepository.timestamp(r.updateTime()),
                r.capitalSource(), r.inputType());
    }

    public void updatePortfolioIndicator(PortfolioIndicatorRow r) {
        String sql = "UPDATE " + TABLE_PORTFOLIO_INDICATOR + " SET PORTFOLIO_LEVEL=?, START_DATE=?, "
                + "END_DATE=?, CREATE_USER=?, CREATE_DEPT=?, CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=?, "
                + "CAPITAL_SOURCE=?, INPUT_TYPE=? WHERE PORTFOLIO_ID=? AND IND_ID=?";
        jdbc.update(sql, r.portfolioLevel(), IndicatorRepository.timestamp(r.startDate()),
                IndicatorRepository.timestamp(r.endDate()), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()), r.capitalSource(), r.inputType(),
                r.portfolioId(), r.indId());
    }

    public List<PackageRow> findPackages(String keyword) {
        StringBuilder sql = new StringBuilder("SELECT " + SELECT_PACKAGE + " FROM " + TABLE_PACKAGE);
        List<Object> args = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" WHERE PTL_BAG_ID LIKE ? OR PTL_BAG_NAME LIKE ?");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
        }
        sql.append(" ORDER BY PTL_BAG_ID");
        return List.copyOf(jdbc.query(sql.toString(), (rs, rowNum) -> mapPackage(rs), args.toArray()));
    }

    public PackageRow findPackage(String bagId) {
        if (bagId == null || bagId.isBlank()) {
            return null;
        }
        List<PackageRow> rows = jdbc.query(
                "SELECT " + SELECT_PACKAGE + " FROM " + TABLE_PACKAGE + " WHERE PTL_BAG_ID = ?",
                (rs, rowNum) -> mapPackage(rs), bagId.trim());
        return rows.isEmpty() ? null : rows.get(0);
    }

    public void insertPackage(PackageRow r) {
        String sql = "INSERT INTO " + TABLE_PACKAGE + " (" + SELECT_PACKAGE + ") VALUES (?,?,?,?,?,?,?)";
        jdbc.update(sql, r.ptlBagId(), r.ptlBagName(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()));
    }

    public void updatePackage(PackageRow r) {
        String sql = "UPDATE " + TABLE_PACKAGE + " SET PTL_BAG_NAME=?, CREATE_USER=?, CREATE_DEPT=?, "
                + "CREATE_TIME=?, UPDATE_USER=?, UPDATE_TIME=? WHERE PTL_BAG_ID=?";
        jdbc.update(sql, r.ptlBagName(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()), r.ptlBagId());
    }

    public List<PackageDtlRow> findPackageDetails(String bagId) {
        if (bagId == null || bagId.isBlank()) {
            return List.of();
        }
        return List.copyOf(jdbc.query(
                "SELECT " + SELECT_PACKAGE_DTL + " FROM " + TABLE_PACKAGE_DTL
                        + " WHERE PTL_BAG_ID = ? ORDER BY PORTFOLIO_ID",
                (rs, rowNum) -> mapPackageDtl(rs), bagId.trim()));
    }

    public void deletePackageDetails(String bagId) {
        jdbc.update("DELETE FROM " + TABLE_PACKAGE_DTL + " WHERE PTL_BAG_ID = ?", bagId);
    }

    public void insertPackageDetail(PackageDtlRow r) {
        String sql = "INSERT INTO " + TABLE_PACKAGE_DTL + " (" + SELECT_PACKAGE_DTL
                + ") VALUES (?,?,?,?,?,?,?,?)";
        jdbc.update(sql, r.ptlBagId(), r.portfolioId(), r.createUser(), r.createDept(),
                IndicatorRepository.timestamp(r.createTime()), r.updateUser(),
                IndicatorRepository.timestamp(r.updateTime()), r.inputType());
    }

    private static PortfolioIndicatorRow mapPortfolioIndicator(ResultSet rs) throws SQLException {
        return new PortfolioIndicatorRow(
                rs.getString("PORTFOLIO_ID"),
                rs.getString("IND_ID"),
                rs.getString("PORTFOLIO_LEVEL"),
                IndicatorRepository.dateTime(rs, "START_DATE"),
                IndicatorRepository.dateTime(rs, "END_DATE"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"),
                rs.getString("CAPITAL_SOURCE"),
                rs.getString("INPUT_TYPE"));
    }

    private static PackageRow mapPackage(ResultSet rs) throws SQLException {
        return new PackageRow(
                rs.getString("PTL_BAG_ID"),
                rs.getString("PTL_BAG_NAME"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"));
    }

    private static PackageDtlRow mapPackageDtl(ResultSet rs) throws SQLException {
        return new PackageDtlRow(
                rs.getString("PTL_BAG_ID"),
                rs.getString("PORTFOLIO_ID"),
                rs.getString("CREATE_USER"),
                rs.getString("CREATE_DEPT"),
                IndicatorRepository.dateTime(rs, "CREATE_TIME"),
                rs.getString("UPDATE_USER"),
                IndicatorRepository.dateTime(rs, "UPDATE_TIME"),
                rs.getString("INPUT_TYPE"));
    }

    public record PortfolioIndicatorRow(
            String portfolioId,
            String indId,
            String portfolioLevel,
            LocalDateTime startDate,
            LocalDateTime endDate,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String capitalSource,
            String inputType) {
    }

    public record PackageRow(
            String ptlBagId,
            String ptlBagName,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime) {
    }

    public record PackageDtlRow(
            String ptlBagId,
            String portfolioId,
            String createUser,
            String createDept,
            LocalDateTime createTime,
            String updateUser,
            LocalDateTime updateTime,
            String inputType) {
    }
}
