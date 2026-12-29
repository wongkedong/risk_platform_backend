package com.jxdatamid.plugin.etl.sample;

import com.jxdatamid.spi.etl.EtlProcessorSpi;
import com.jxdatamid.spi.model.DataRecord;
import com.jxdatamid.spi.model.ProcessOutcome;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Processor plugin for sample A targeting {@code dwd_ast_info}.
 * Covers all 171 baseline columns, fills type-safe defaults for missing non-nullable columns
 * ({@code COL_RATE=0}, {@code REPO_INITIAL_DATE/REPO_DUE_DATE=1970-01-01}) and only maps the
 * explicitly whitelisted historical spelling columns.
 */
public class DwdAstInfoProcessorPlugin implements EtlProcessorSpi {

    public static final String PROCESSOR_ID = "dwd-ast-info-processor";
    public static final String TARGET_TABLE = "dwd_ast_info";

    public static final LocalDate DEFAULT_DATE = LocalDate.of(1970, 1, 1);
    public static final LocalDateTime DEFAULT_DATE_TIME = LocalDateTime.of(1970, 1, 1, 0, 0);

    private static final List<String> TARGET_COLUMNS = List.of(
            "MARKET_ID", "EXTERNAL_ID", "DATASOURCE_TYPE", "VDATE", "MDATE", "OPEN_TYPE", "BOARD",
            "OUPON_SPECIES", "SEC_ID", "SEC_ABBR", "SEC_NAME", "SEC_TYPE", "SEC_TYPE2", "SEC_TYPE3",
            "WIND_TYPE", "WIND_TYPE2", "FC_TYPE", "FC_TYPE2", "JUYUAN_TYPE", "JUYUAN_TYPE2",
            "TRADE_MARKET", "CUSTOMER_NAME", "CUSTOMER_ABBR", "INDUSTRY_GB", "INDUSTRY_GB2",
            "INDUSTRY_ZJH", "INDUSTRY_ZJH2", "INDUSTRY_CH", "INDUSTRY_CH2", "INDUSTRY_SW",
            "INDUSTRY_SW2", "INDUSTRY_WIND", "INDUSTRY_WIND2", "PROVINCE", "CITY", "COUNTY",
            "ORG_TYPE_FC", "PUBLISH_DATE", "CCY", "COUNTRY", "START_DATE", "END_DATE",
            "OPTION_SEC_TYPE", "OPTION_STRUCTURE", "PERFORMANCE", "INVEST_TYPE", "BLN_AREA",
            "STOCK_INVEST_TYPE", "STOCT_INVEST_NATURE", "INVEST_SIDE", "REPO_DIRECTION",
            "OPERATING_MODE", "FUND_TYPE", "INVESTMENT_AREA", "IS_CLASS_BABY_FUND", "FUND_STYLE",
            "INVEST_RISK_TYPE", "SFBB", "FIRSTINVESTSTYLE", "SFFJ", "CREDIT_ENHANCEMENT_TYPE",
            "GUARANT_MODE", "INVEST_NATURE", "BILL_MEDIUM", "SETTLE_SPEED", "UNDER_SEC_ID",
            "PAYMENTS", "INTEREST_RATE", "RATE_TYPE", "RISK_RATING", "RATE_RULE",
            "CLAIMS_INVEST_TYPE", "MORTGAGE_PLEDGE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER",
            "UPDATE_TIME", "INPUT_TYPE", "SEC_INSTITUTION", "IS_MODIFY", "CJ_REPO_DAYS",
            "BETA_RATE", "_sign", "INVEST_DEPT", "IMGR_ID_NAME", "IS_OUTSOURCING",
            "COL_INFORMATION", "GUARANTOR", "COL_TYPE", "COL_RATE", "G06_TYPE1", "G06_TYPE2",
            "G06_TYPE3", "G06_TYPE4", "G06_TYPE5", "INDUSTRY_GMJJ", "INDUSTRY_GMJJ2", "IS_JRJG",
            "JRJG_TYPE", "BANK_TYPE", "CHENG_TOU_ELVEL", "IS_SEC_BOND", "PERP_BOND_FLAG",
            "COMPANY_NATURE", "SEC_TYPE4", "INDUSTRY_ZJH3", "INDUSTRY_ZJH4", "INDUSTRY_SW3",
            "INDUSTRY_WIND3", "INDUSTRY_WIND4", "INDUSTRY_GMJJ3", "INDUSTRY_GMJJ4", "SEC_TYPE5",
            "WIND_TYPE3", "CHENG_TOU_FALG", "CHL_ID", "CHL_MANAGER", "IS_AD_DRAW", "RATE",
            "INT_INDU_TYPE", "INT_FIRST_INDU", "INVEST_STRATEGY", "APPRAISAL_BENCHMARK",
            "SPV_CLASSIFY", "DEFAULT_DATE", "BX_DEFAULT_DATE", "LIQUIDATION_DAY", "ASSET_BOT_TYPE",
            "OPEN_FREQUENCY", "IS_TIER2_CAPITAL", "ACTUALCONTROLLER_NAME", "ISSUE_AMT",
            "ZY_TYPE_ONE", "ZY_TYPE_TWO", "CGS_TYPE_ONE", "CGS_TYPE_TWO", "FGX", "POC_SFHQ",
            "PUBLISH_PRIVATE", "PREPENETRATE_III_TYPE", "BEPENETRATE_III_TYPE",
            "ASET_CLASS_LVL1_CODE", "ASET_CLASS_LVL2_CODE", "ASET_CLASS_LVL3_CODE",
            "ADV_RPYL_ARGMT_FLAG", "ASET_VLA_WAY_CODE", "ASET_RISK_LVL_CODE", "CVRB_FLAG",
            "EXBD_FLAG", "OTBD_FLAG", "PLAN_CLSC_ASET_FLAG", "SVN_TYPE_CODE",
            "NTCE_SVN_TYPE_CODE", "HAVE_CNDT_WTDL_FLAG", "LSTD_DATE", "NON_BANK_ISTN_CATE_CODE",
            "CRDT_BEAR_PTY", "INDUSTRY_ZZ", "CALC_RULE", "COUPON_TYPE", "CUSTODIANS_XJ_FLAG",
            "SPV_MANAGER_MODE", "PYNT_FRQ_CODE", "BASERATECODE", "IS_HKSTOCK_HSINDEX", "NMNL_AMT",
            "IS_PRIVATE_PLACEMENT", "REPO_INITIAL_DATE", "REPO_DUE_AMT", "REPO_INITIAL_AMT",
            "REPO_DUE_DATE");

    private static final Set<String> TARGET_COLUMN_SET = Collections.unmodifiableSet(
            new LinkedHashSet<>(TARGET_COLUMNS));

    private static final List<String> NON_NULLABLE_COLUMNS = List.of(
            "SEC_ID", "START_DATE", "END_DATE", "CREATE_USER", "CREATE_TIME", "UPDATE_USER",
            "UPDATE_TIME", "_sign", "COL_RATE", "REPO_INITIAL_DATE", "REPO_DUE_DATE");

    private static final Map<String, String> HISTORICAL_ALIASES = Map.of(
            "COUPON_SPECIES", "OUPON_SPECIES",
            "STOCK_INVEST_NATURE", "STOCT_INVEST_NATURE",
            "CHENG_TOU_LEVEL", "CHENG_TOU_ELVEL",
            "CHENG_TOU_FLAG", "CHENG_TOU_FALG");

    private static final Set<String> HISTORICAL_SPELLING_WHITELIST = Set.of(
            "OUPON_SPECIES", "STOCT_INVEST_NATURE", "CHENG_TOU_ELVEL", "CHENG_TOU_FALG");

    private static final Map<String, Object> NON_NULL_DEFAULTS = buildDefaults();

    private static Map<String, Object> buildDefaults() {
        Map<String, Object> defaults = new LinkedHashMap<>();
        defaults.put("SEC_ID", "");
        defaults.put("START_DATE", DEFAULT_DATE);
        defaults.put("END_DATE", DEFAULT_DATE);
        defaults.put("CREATE_USER", "");
        defaults.put("CREATE_TIME", DEFAULT_DATE_TIME);
        defaults.put("UPDATE_USER", "");
        defaults.put("UPDATE_TIME", DEFAULT_DATE_TIME);
        defaults.put("_sign", 1);
        defaults.put("COL_RATE", BigDecimal.ZERO);
        defaults.put("REPO_INITIAL_DATE", DEFAULT_DATE);
        defaults.put("REPO_DUE_DATE", DEFAULT_DATE);
        return Collections.unmodifiableMap(defaults);
    }

    @Override
    public String processorId() {
        return PROCESSOR_ID;
    }

    public static List<String> targetColumns() {
        return TARGET_COLUMNS;
    }

    public static int columnCount() {
        return TARGET_COLUMNS.size();
    }

    public static Map<String, Object> nonNullableDefaults() {
        return NON_NULL_DEFAULTS;
    }

    public static List<String> nonNullableColumns() {
        return NON_NULLABLE_COLUMNS;
    }

    public static Set<String> historicalSpellingWhitelist() {
        return HISTORICAL_SPELLING_WHITELIST;
    }

    public static Map<String, String> historicalSpellingAliases() {
        return HISTORICAL_ALIASES;
    }

    @Override
    public List<ProcessOutcome> processChunk(List<DataRecord> chunk, Map<String, Object> options) {
        if (chunk == null || chunk.isEmpty()) {
            return List.of();
        }
        List<ProcessOutcome> outcomes = new ArrayList<>(chunk.size());
        for (DataRecord record : chunk) {
            Map<String, Object> normalized = normalizeValues(record == null ? Map.of() : record.values());
            long index = record == null ? 0L : record.index();
            outcomes.add(ProcessOutcome.pass(new DataRecord(index, normalized)));
        }
        return outcomes;
    }

    /**
     * Normalizes a record into the exact 171-column dwd_ast_info layout with safe defaults.
     */
    public static Map<String, Object> normalizeValues(Map<String, Object> rawValues) {
        Map<String, Object> raw = rawValues == null ? Map.of() : rawValues;
        Map<String, Object> exact = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String upper = entry.getKey().trim().toUpperCase(Locale.ROOT);
            String column = "_SIGN".equals(upper) ? "_sign" : upper;
            if (TARGET_COLUMN_SET.contains(column)) {
                exact.put(column, entry.getValue());
            }
        }
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String upper = entry.getKey().trim().toUpperCase(Locale.ROOT);
            String mapped = HISTORICAL_ALIASES.get(upper);
            if (mapped != null && !exact.containsKey(mapped)) {
                exact.put(mapped, entry.getValue());
            }
        }
        Map<String, Object> output = new LinkedHashMap<>(TARGET_COLUMNS.size() * 2);
        for (String column : TARGET_COLUMNS) {
            Object value = exact.get(column);
            if (value == null) {
                value = NON_NULL_DEFAULTS.get(column);
            }
            if ("COL_RATE".equals(column) && value != null) {
                value = coerceDecimal(value);
            }
            if ("_sign".equals(column) && value != null) {
                value = coerceSign(value);
            }
            output.put(column, value);
        }
        return Collections.unmodifiableMap(output);
    }

    private static Object coerceDecimal(Object value) {
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        if (value instanceof Number number) {
            return new BigDecimal(number.toString());
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(text);
        } catch (NumberFormatException ex) {
            return BigDecimal.ZERO;
        }
    }

    private static Object coerceSign(Object value) {
        if (value instanceof Number number) {
            return number.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (NumberFormatException ex) {
            return 1;
        }
    }
}
