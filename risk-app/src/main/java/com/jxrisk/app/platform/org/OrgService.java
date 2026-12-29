package com.jxrisk.app.platform.org;

import com.jxdatamid.spi.infra.CacheEnvelope;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxrisk.app.platform.cache.CacheKeyBuilder;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the active institution tree from {@code sys_organ} and caches it with the unified
 * eight-segment cache key ({@code v1:default:platform:org:tree:latest:root:digest}).
 */
@Service
public class OrgService {

    public static final long ORG_TREE_TTL_SECONDS = 1800L;
    private static final String TENANT_ID = "default";
    private static final String DOMAIN = "platform";
    private static final String CACHE_NAME = "org";
    private static final String SCOPE = "tree";

    private final OrgRepository repository;
    private final ResultCacheSpi cache;

    public OrgService(OrgRepository repository, ResultCacheSpi cache) {
        this.repository = repository;
        this.cache = cache;
    }

    public List<OrgNode> getOrgTree() {
        String key = cacheKey();
        CacheEnvelope template = new CacheEnvelope(
                key,
                TENANT_ID,
                CacheKeyBuilder.DEFAULT_NAMESPACE_VERSION,
                TENANT_ID,
                DOMAIN,
                CACHE_NAME,
                SCOPE,
                CacheKeyBuilder.LATEST,
                "_",
                List.of(),
                List.of("sys_organ"),
                List.of(),
                CacheKeyBuilder.paramDigest(Map.of()),
                Instant.now(),
                ORG_TREE_TTL_SECONDS,
                "1",
                cache.currentEpoch(TENANT_ID),
                null);
        CacheEnvelope envelope = cache.getOrCompute(
                key, template, ORG_TREE_TTL_SECONDS, this::buildTree);
        Object payload = envelope.payload();
        if (payload instanceof List<?> list) {
            List<OrgNode> result = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item instanceof OrgNode node) {
                    result.add(node);
                }
            }
            return List.copyOf(result);
        }
        return List.of();
    }

    public static String cacheKey() {
        return CacheKeyBuilder.build(TENANT_ID, DOMAIN, CACHE_NAME, SCOPE,
                CacheKeyBuilder.LATEST, "_", Map.of());
    }

    private List<OrgNode> buildTree() {
        List<OrgRepository.OrgRow> rows = repository.findActiveOrgs();
        Map<String, MutableNode> nodes = new LinkedHashMap<>();
        for (OrgRepository.OrgRow row : rows) {
            if (row.orgId() == null || row.orgId().isBlank() || nodes.containsKey(row.orgId())) {
                continue;
            }
            nodes.put(row.orgId(), new MutableNode(row.orgId(), row.orgName(), row.parentOrgId()));
        }
        List<MutableNode> roots = new ArrayList<>();
        for (MutableNode node : nodes.values()) {
            String parentId = node.parentId;
            if (parentId == null || parentId.isBlank()
                    || parentId.equals(node.orgId)
                    || !nodes.containsKey(parentId)) {
                roots.add(node);
            } else {
                nodes.get(parentId).children.add(node);
            }
        }
        List<OrgNode> result = new ArrayList<>();
        Set<String> visited = new LinkedHashSet<>();
        for (MutableNode root : roots) {
            result.add(root.toNode(visited));
        }
        // Guard against orphan cycles not reachable from root nodes.
        for (MutableNode node : nodes.values()) {
            if (!visited.contains(node.orgId)) {
                result.add(node.toNode(visited));
            }
        }
        return List.copyOf(result);
    }

    public record OrgNode(String orgId, String orgName, String parentId, List<OrgNode> children) {
        public OrgNode {
            children = children == null ? List.of() : List.copyOf(children);
        }
    }

    private static final class MutableNode {
        private final String orgId;
        private final String orgName;
        private final String parentId;
        private final List<MutableNode> children = new ArrayList<>();

        private MutableNode(String orgId, String orgName, String parentId) {
            this.orgId = orgId;
            this.orgName = orgName;
            this.parentId = parentId;
        }

        private OrgNode toNode(Set<String> visited) {
            if (!visited.add(orgId)) {
                return new OrgNode(orgId, orgName, parentId, List.of());
            }
            List<OrgNode> childNodes = new ArrayList<>();
            for (MutableNode child : children) {
                childNodes.add(child.toNode(visited));
            }
            return new OrgNode(orgId, orgName, parentId, childNodes);
        }
    }
}
