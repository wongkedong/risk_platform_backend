package com.jxrisk.app.platform.rbac;

import com.jxrisk.app.platform.auth.AuthRepository;
import com.jxrisk.app.platform.auth.AuthorityProvider;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.app.platform.auth.Workspaces;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Unified RBAC service: merges menus and button permissions from {@code GD-ZHFX} and
 * {@code TICM-ZT}, builds the menu tree and exposes method-level permission checks.
 */
@Service
public class RbacMenuService implements AuthorityProvider {

    private final RbacRepository repository;
    private final AuthRepository authRepository;

    public RbacMenuService(RbacRepository repository, AuthRepository authRepository) {
        this.repository = repository;
        this.authRepository = authRepository;
    }

    @Override
    public Set<String> permissionsOf(String userId, String orgId, String adminFlag) {
        if (isSuperAdmin(userId, adminFlag)) {
            return collectPermissions(true, List.of());
        }
        List<String> roleIds = roleIdsOf(userId);
        return collectPermissions(false, roleIds);
    }

    @Override
    public Set<String> workspacesOf(String userId, String orgId, String adminFlag) {
        boolean admin = isSuperAdmin(userId, adminFlag);
        if (admin) {
            return new LinkedHashSet<>(List.of(Workspaces.BUSINESS, Workspaces.ADMIN));
        }
        List<String> roleIds = roleIdsOf(userId);
        Set<String> permittedModuleIds = repository.findPermittedModuleIds(roleIds);
        boolean hasBusiness = false;
        boolean hasAdmin = false;
        for (RbacRepository.ModuleRow module : repository.findActiveModules()) {
            if (!permittedModuleIds.contains(module.moduleId())) {
                continue;
            }
            String domain = Workspaces.domainOf(module.permitFlag());
            if (Workspaces.BUSINESS.equals(domain)) {
                hasBusiness = true;
            } else if (Workspaces.ADMIN.equals(domain)) {
                hasAdmin = true;
            }
        }
        Set<String> workspaces = new LinkedHashSet<>();
        if (hasBusiness) {
            workspaces.add(Workspaces.BUSINESS);
        }
        if (hasAdmin) {
            workspaces.add(Workspaces.ADMIN);
        }
        if (workspaces.isEmpty()) {
            if ("Y".equalsIgnoreCase(adminFlag)) {
                workspaces.add(Workspaces.ADMIN);
            } else {
                workspaces.add(Workspaces.BUSINESS);
            }
        }
        return workspaces;
    }

    public ProfileResponse buildProfile(CurrentUserContext.CurrentUser currentUser) {
        String userId = currentUser.userId();
        AuthRepository.UserRow userRow = authRepository.findUser(userId).orElse(null);
        String adminFlag = userRow != null && userRow.adminFlag() != null && !userRow.adminFlag().isBlank()
                ? userRow.adminFlag() : currentUser.adminFlag();
        String orgId = userRow != null && userRow.orgId() != null && !userRow.orgId().isBlank()
                ? userRow.orgId() : currentUser.orgId();
        boolean admin = isSuperAdmin(userId, adminFlag);
        List<RbacRepository.RoleRow> roles = repository.findRolesByUserId(userId);
        List<String> roleIds = roles.stream().map(RbacRepository.RoleRow::roleId).toList();
        Set<String> permissions = collectPermissions(admin, roleIds);
        for (String permission : currentUser.permissions()) {
            addPermission(permissions, permission);
        }
        List<String> workspaces = List.copyOf(workspacesOf(userId, orgId, adminFlag));
        List<MenuNode> menus = buildMenuTree(admin, roleIds, workspaces);
        Map<String, List<MenuNode>> menusByWorkspace = new LinkedHashMap<>();
        for (String workspace : workspaces) {
            menusByWorkspace.put(workspace, List.copyOf(buildMenuTree(admin, roleIds, List.of(workspace))));
        }

        UserView user = new UserView(
                userId,
                userRow != null && userRow.username() != null ? userRow.username() : userId,
                orgId,
                adminFlag,
                userRow != null && userRow.status() != null ? userRow.status() : 1,
                admin);
        List<RoleView> roleViews = roles.stream().map(r -> new RoleView(r.roleId(), r.roleName())).toList();
        return new ProfileResponse(user, roleViews, List.copyOf(permissions), menus,
                workspaces, menusByWorkspace);
    }

    /**
     * Method-level permission helper usable from {@code @PreAuthorize("@rbacMenuService.hasPermission('...')")}.
     */
    public boolean hasPermission(String permission) {
        if (permission == null || permission.isBlank()) {
            return false;
        }
        CurrentUserContext.CurrentUser currentUser = CurrentUserContext.require();
        if (currentUser.isAdmin()) {
            return true;
        }
        return permissionsOf(currentUser.userId(), currentUser.orgId(), currentUser.adminFlag())
                .contains(permission);
    }

    public boolean isSuperAdmin(String userId, String adminFlag) {
        return "padmin".equals(userId) || "S".equalsIgnoreCase(adminFlag);
    }

    private List<String> roleIdsOf(String userId) {
        return repository.findRolesByUserId(userId).stream()
                .map(RbacRepository.RoleRow::roleId)
                .toList();
    }

    private Set<String> collectPermissions(boolean admin, List<String> roleIds) {
        Set<String> result = new LinkedHashSet<>();
        List<RbacRepository.ModuleRow> modules = repository.findActiveModules();
        if (admin) {
            for (RbacRepository.ModuleRow module : modules) {
                addPermission(result, module.permissionTag());
            }
            for (String tag : repository.findAdminButtonPermissionTags()) {
                addPermission(result, tag);
            }
            return result;
        }
        Set<String> permittedModuleIds = repository.findPermittedModuleIds(roleIds);
        for (RbacRepository.ModuleRow module : modules) {
            if (permittedModuleIds.contains(module.moduleId())) {
                addPermission(result, module.permissionTag());
            }
        }
        for (String tag : repository.findRoleButtonPermissionTags(roleIds)) {
            addPermission(result, tag);
        }
        return result;
    }

    private List<MenuNode> buildMenuTree(boolean admin, List<String> roleIds, List<String> workspaces) {
        List<RbacRepository.ModuleRow> allModules = repository.findActiveModules();
        Set<String> permittedModuleIds = admin ? null : repository.findPermittedModuleIds(roleIds);
        Map<String, MutableMenu> nodeMap = new LinkedHashMap<>();
        for (RbacRepository.ModuleRow module : allModules) {
            if (permittedModuleIds != null && !permittedModuleIds.contains(module.moduleId())) {
                continue;
            }
            if (workspaces != null && !workspaces.isEmpty()
                    && !isDomainVisible(module.permitFlag(), workspaces)) {
                continue;
            }
            nodeMap.put(module.moduleId(), new MutableMenu(module));
        }
        List<MutableMenu> roots = new ArrayList<>();
        for (MutableMenu node : nodeMap.values()) {
            String parentId = node.module.parentModuleId();
            if (parentId == null || parentId.isBlank()
                    || parentId.equals(node.module.moduleId())
                    || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                nodeMap.get(parentId).children.add(node);
            }
        }
        Comparator<MutableMenu> comparator = Comparator
                .comparingInt((MutableMenu m) -> m.module.order() == null ? 0 : m.module.order())
                .thenComparing(m -> m.module.moduleId() == null ? "" : m.module.moduleId());
        sortRecursively(roots, comparator);
        // Guard against orphan cyclic nodes not reachable from roots.
        Set<String> reachable = new LinkedHashSet<>();
        collectReachable(roots, reachable);
        for (MutableMenu node : nodeMap.values()) {
            if (!reachable.contains(node.module.moduleId())) {
                roots.add(node);
                sortRecursively(roots, comparator);
                break;
            }
        }
        return roots.stream().map(MutableMenu::toNode).toList();
    }

    private static boolean isDomainVisible(String permitFlag, List<String> workspaces) {
        String domain = Workspaces.domainOf(permitFlag);
        if (Workspaces.COMMON.equals(domain)) {
            return true;
        }
        return workspaces.contains(domain);
    }

    private static void sortRecursively(List<MutableMenu> nodes, Comparator<MutableMenu> comparator) {
        nodes.sort(comparator);
        for (MutableMenu node : nodes) {
            sortRecursively(node.children, comparator);
        }
    }

    private static void collectReachable(List<MutableMenu> nodes, Set<String> reachable) {
        for (MutableMenu node : nodes) {
            if (node.module.moduleId() != null && reachable.add(node.module.moduleId())) {
                collectReachable(node.children, reachable);
            }
        }
    }

    private static void addPermission(Set<String> target, String tag) {
        if (tag != null && !tag.isBlank()) {
            target.add(tag.trim());
        }
    }

    private static final class MutableMenu {
        private final RbacRepository.ModuleRow module;
        private final List<MutableMenu> children = new ArrayList<>();

        private MutableMenu(RbacRepository.ModuleRow module) {
            this.module = module;
        }

        private MenuNode toNode() {
            List<MenuNode> childNodes = children.stream().map(MutableMenu::toNode).toList();
            return new MenuNode(
                    module.moduleId(),
                    module.moduleName(),
                    module.parentModuleId(),
                    module.groupId(),
                    module.sysId(),
                    module.moduleType(),
                    module.order(),
                    module.icon(),
                    module.permissionTag(),
                    module.showFlag(),
                    module.urlPath(),
                    module.routerUrl(),
                    module.componentUrl(),
                    Workspaces.domainOf(module.permitFlag()),
                    childNodes);
        }
    }

    public record ProfileResponse(UserView user, List<RoleView> roles, List<String> permissions,
                                  List<MenuNode> menus, List<String> workspaces,
                                  Map<String, List<MenuNode>> menusByWorkspace) {
        public ProfileResponse {
            roles = roles == null ? List.of() : List.copyOf(roles);
            permissions = permissions == null ? List.of() : List.copyOf(permissions);
            menus = menus == null ? List.of() : List.copyOf(menus);
            workspaces = workspaces == null ? List.of() : List.copyOf(workspaces);
            menusByWorkspace = menusByWorkspace == null
                    ? Map.of() : Map.copyOf(menusByWorkspace);
        }
    }

    public record UserView(String userId, String username, String orgId, String adminFlag,
                           Integer status, boolean admin) {
    }

    public record RoleView(String roleId, String roleName) {
    }

    public record MenuNode(String moduleId, String moduleName, String parentModuleId, String groupId,
                           String sysId, String moduleType, Integer order, String icon,
                           String permissionTag, String showFlag, String urlPath, String routerUrl,
                           String componentUrl, String workspace, List<MenuNode> children) {
        public MenuNode {
            children = children == null ? List.of() : List.copyOf(children);
        }
    }
}
