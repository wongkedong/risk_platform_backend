package com.jxrisk.app.platform.web;

import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.FeatureModuleDescriptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Platform capability endpoint aggregating all registered feature module descriptors.
 */
@RestController
@RequestMapping("/api/v1/platform")
public class CapabilityController {

    private final ObjectProvider<FeatureModuleDescriptor> descriptorProvider;

    public CapabilityController(ObjectProvider<FeatureModuleDescriptor> descriptorProvider) {
        this.descriptorProvider = descriptorProvider;
    }

    @GetMapping("/capabilities")
    public ApiResponse<Map<String, Object>> capabilities() {
        List<FeatureModuleDescriptor> modules = descriptorProvider.stream()
                .sorted(Comparator.comparing(FeatureModuleDescriptor::moduleId))
                .toList();

        List<Map<String, Object>> moduleViews = modules.stream()
                .map(m -> {
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("moduleId", m.moduleId());
                    view.put("name", m.name());
                    view.put("version", m.version());
                    view.put("requiredModules", m.requiredModules());
                    view.put("enabled", m.enabled());
                    return view;
                })
                .toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("modules", moduleViews);
        body.put("total", moduleViews.size());
        return ApiResponse.ok(body);
    }
}
