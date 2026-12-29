package com.jxrisk.app.platform.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Validates the combination of {@code app.role} and {@code jxdatamid.infra.mode} at startup.
 * In light infra mode only {@code app.role=all} is allowed, because the single-process local
 * cache/queue would otherwise be inconsistent across roles.
 */
@Component
public class AppRoleValidator implements ApplicationRunner {

    public static final String ROLE_PROPERTY = "app.role";
    public static final String INFRA_MODE_PROPERTY = "jxdatamid.infra.mode";
    public static final Set<String> ALLOWED_ROLES = Set.of("all", "biz", "datamid", "worker");
    public static final Set<String> ALLOWED_INFRA_MODES = Set.of("light", "heavy");

    private final Environment environment;

    public AppRoleValidator(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void run(ApplicationArguments args) {
        validate();
    }

    void validate() {
        String role = normalize(environment.getProperty(ROLE_PROPERTY, "all"));
        String infraMode = normalize(environment.getProperty(INFRA_MODE_PROPERTY, "light"));

        if (!ALLOWED_ROLES.contains(role)) {
            throw new IllegalStateException(
                    "Invalid app.role='" + role + "' (property " + ROLE_PROPERTY + "). Allowed values: " + ALLOWED_ROLES);
        }
        if (!ALLOWED_INFRA_MODES.contains(infraMode)) {
            throw new IllegalStateException(
                    "Invalid jxdatamid.infra.mode='" + infraMode + "' (property " + INFRA_MODE_PROPERTY
                            + "). Allowed values: " + ALLOWED_INFRA_MODES);
        }
        if ("light".equals(infraMode) && !"all".equals(role)) {
            throw new IllegalStateException(
                    "非法模式组合: app.role=" + role + " 与 jxdatamid.infra.mode=light 不兼容。"
                            + "轻量模式使用单进程本地缓存/队列，必须以 --app.role=all 启动；"
                            + "如需多角色拆分请使用 --jxdatamid.infra.mode=heavy。");
        }
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(java.util.Locale.ROOT);
    }
}
