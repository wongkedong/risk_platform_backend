package com.jxrisk.app.acl.fin;

import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Routes fin invocations into strictly isolated online and heavy node pools.
 * No registry lookup or hard-coded node address is used; all nodes come from configuration.
 */
@Component
public class FinNodeRouter {

    public enum FinGroup {
        ONLINE,
        HEAVY
    }

    public record FinRoute(FinGroup group, String node, Duration timeout, boolean asyncRequired) {
    }

    private static final List<String> ONLINE_EXACT = List.of(
            "/robot_tool/query_ind_libs",
            "/robot_tool/query_ind_class");

    private final AclProperties properties;
    private final AtomicInteger onlineCursor = new AtomicInteger();
    private final AtomicInteger heavyCursor = new AtomicInteger();
    private final Semaphore onlinePermits;
    private final Semaphore heavyPermits;

    public FinNodeRouter(AclProperties properties) {
        this.properties = properties;
        this.onlinePermits = new Semaphore(Math.max(1, properties.getFin().getOnline().getMaxConcurrency()), true);
        this.heavyPermits = new Semaphore(Math.max(1, properties.getFin().getHeavy().getMaxConcurrency()), true);
    }

    public FinRoute route(String endpoint, Map<String, Object> params) {
        String normalizedEndpoint = normalizeEndpoint(endpoint);
        boolean exportFlag = hasExportFlag(params);
        boolean heavyOnly = isHeavyOnlyEndpoint(normalizedEndpoint);
        if (exportFlag || heavyOnly || !isOnlineWhitelisted(normalizedEndpoint)) {
            return new FinRoute(FinGroup.HEAVY, nextHeavyNode(), properties.getFin().getHeavy().getTimeout(), true);
        }
        return new FinRoute(FinGroup.ONLINE, nextOnlineNode(), properties.getFin().getOnline().getTimeout(), false);
    }

    public FinRoute onlineRoute(String endpoint, Map<String, Object> params) {
        FinRoute route = route(endpoint, params);
        if (route.group() != FinGroup.ONLINE) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER,
                    "该请求必须走异步导出/重算队列，禁止在在线组同步执行");
        }
        return route;
    }

    public FinRoute routeForEndpoint(String endpoint) {
        return route(endpoint, Map.of());
    }

    public boolean isOnlineWhitelisted(String endpoint) {
        String normalized = normalizeEndpoint(endpoint);
        if (ONLINE_EXACT.contains(normalized)) {
            return true;
        }
        return normalized.startsWith("/robot_tool/get_") || normalized.startsWith("/olap/get_olap_");
    }

    public boolean isHeavyOnlyEndpoint(String endpoint) {
        String normalized = normalizeEndpoint(endpoint).toLowerCase(Locale.ROOT);
        if (normalized.contains("stress_test") || normalized.contains("stress_test_base")) {
            return true;
        }
        if (normalized.startsWith("/job/run_batch")) {
            return true;
        }
        return normalized.startsWith("/robot_tool/downloadexportfile")
                || normalized.startsWith("/robot_tool/cleanupexporttask");
    }

    public boolean hasExportFlag(Map<String, Object> params) {
        if (params == null || params.isEmpty()) {
            return false;
        }
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (isExportFlagKey(normalizeKey(entry.getKey())) && isTruthy(entry.getValue())) {
                return true;
            }
            if (entry.getValue() instanceof Map<?, ?> nested) {
                for (Map.Entry<?, ?> nestedEntry : nested.entrySet()) {
                    if (isExportFlagKey(normalizeKey(String.valueOf(nestedEntry.getKey())))
                            && isTruthy(nestedEntry.getValue())) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean isExportFlagKey(String normalizedKey) {
        return normalizedKey.equals(normalizeKey("is_async_export"))
                || normalizedKey.equals(normalizeKey("is_export"))
                || normalizedKey.equals(normalizeKey("isExport"))
                || normalizedKey.equals(normalizeKey("exportFlag"));
    }

    public String nextOnlineNode() {
        return selectNode(properties.getFin().getOnline().getNodes(), onlineCursor, "fin-online");
    }

    public String nextHeavyNode() {
        return selectNode(properties.getFin().getHeavy().getNodes(), heavyCursor, "fin-heavy");
    }

    /**
     * Download/cleanup operations are sticky to the worker node that produced the export file.
     */
    public String stickyNode(String workerNode) {
        if (workerNode != null && !workerNode.isBlank()) {
            String trimmed = workerNode.trim();
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
            }
        }
        return nextHeavyNode();
    }

    public void acquirePermit(FinGroup group, Duration timeout) {
        Semaphore semaphore = group == FinGroup.HEAVY ? heavyPermits : onlinePermits;
        Duration wait = timeout == null || timeout.isNegative() || timeout.isZero()
                ? Duration.ofMillis(50) : timeout;
        try {
            if (!semaphore.tryAcquire(wait.toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS)) {
                throw new PlatformException(ErrorCode.FIN_TIMEOUT,
                        "fin 调用并发已达上限(" + group + ")");
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE, "fin 调用被中断", ex);
        }
    }

    public void releasePermit(FinGroup group) {
        Semaphore semaphore = group == FinGroup.HEAVY ? heavyPermits : onlinePermits;
        semaphore.release();
    }

    private static String selectNode(List<String> nodes, AtomicInteger cursor, String groupName) {
        List<String> candidates = normalizeNodes(nodes);
        if (candidates.isEmpty()) {
            throw new PlatformException(ErrorCode.FIN_UNREACHABLE,
                    groupName + " 节点池未配置");
        }
        int index = Math.floorMod(cursor.getAndIncrement(), candidates.size());
        return candidates.get(index);
    }

    private static List<String> normalizeNodes(List<String> nodes) {
        List<String> result = new ArrayList<>();
        if (nodes == null) {
            return result;
        }
        for (String node : nodes) {
            if (node == null || node.isBlank()) {
                continue;
            }
            String trimmed = node.trim();
            while (trimmed.endsWith("/")) {
                trimmed = trimmed.substring(0, trimmed.length() - 1);
            }
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    private static String normalizeEndpoint(String endpoint) {
        if (endpoint == null) {
            return "";
        }
        String trimmed = endpoint.trim();
        int query = trimmed.indexOf('?');
        if (query >= 0) {
            trimmed = trimmed.substring(0, query);
        }
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            int scheme = trimmed.indexOf("://");
            int pathStart = trimmed.indexOf('/', scheme + 3);
            trimmed = pathStart >= 0 ? trimmed.substring(pathStart) : "/";
        }
        if (!trimmed.startsWith("/")) {
            trimmed = "/" + trimmed;
        }
        return trimmed;
    }

    private static String normalizeKey(String key) {
        if (key == null) {
            return "";
        }
        return key.toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
    }

    private static boolean isTruthy(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() == 1 || number.doubleValue() == 1.0d;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return "true".equals(text) || "1".equals(text) || "y".equals(text) || "yes".equals(text);
    }
}
