package com.jxrisk.app.platform.org;

import com.jxrisk.app.platform.config.PlatformDataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Read-only repository for the institution tree table {@code sys_organ}.
 */
@Repository
public class OrgRepository {

    private final JdbcTemplate jdbc;

    public OrgRepository(PlatformDataSource platformDataSource) {
        this.jdbc = platformDataSource.jdbcTemplate();
    }

    public List<OrgRow> findActiveOrgs() {
        return List.copyOf(jdbc.query(
                "SELECT ORGID, SUPTOTORG, ORGNAME FROM sys_organ WHERE EFFECTFLAG = 'E' ORDER BY ORGID",
                (rs, rowNum) -> new OrgRow(
                        rs.getString("ORGID"),
                        rs.getString("SUPTOTORG"),
                        rs.getString("ORGNAME"))));
    }

    public record OrgRow(String orgId, String parentOrgId, String orgName) {
    }
}
