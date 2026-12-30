package com.jxrisk.app.features.stresstest.engine;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.ext.api.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Routes stress-test tasks to the configured {@link StressExecutionEngine} implementation.
 */
@Component
@ConditionalOnProperty(name = "features.stresstest.enabled", havingValue = "true", matchIfMissing = true)
public class StressEngineRouter {

    private final Map<String, StressExecutionEngine> engines;
    private final String defaultEngine;

    public StressEngineRouter(List<StressExecutionEngine> engines,
                              @Value("${features.stresstest.default-engine:local-deterministic}")
                              String defaultEngine) {
        Map<String, StressExecutionEngine> map = new LinkedHashMap<>();
        if (engines != null) {
            for (StressExecutionEngine engine : engines) {
                if (engine != null && engine.engineType() != null) {
                    map.put(engine.engineType().trim().toLowerCase(Locale.ROOT), engine);
                }
            }
        }
        this.engines = Map.copyOf(map);
        String configured = defaultEngine == null || defaultEngine.isBlank()
                ? LocalDeterministicStressEngine.ENGINE_TYPE : defaultEngine.trim().toLowerCase(Locale.ROOT);
        this.defaultEngine = configured;
    }

    public String defaultEngine() {
        return defaultEngine;
    }

    public List<String> engineTypes() {
        return engines.keySet().stream().sorted().toList();
    }

    public boolean supports(String engineType) {
        String key = normalize(engineType);
        return key != null && engines.containsKey(key);
    }

    public StressExecutionEngine route(String engineType) {
        String key = normalize(engineType);
        if (key == null || key.isEmpty()) {
            key = defaultEngine;
        }
        StressExecutionEngine engine = engines.get(key);
        if (engine == null) {
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "不支持的压测执行引擎: " + engineType);
        }
        return engine;
    }

    private static String normalize(String engineType) {
        if (engineType == null || engineType.isBlank()) {
            return null;
        }
        return engineType.trim().toLowerCase(Locale.ROOT);
    }
}
