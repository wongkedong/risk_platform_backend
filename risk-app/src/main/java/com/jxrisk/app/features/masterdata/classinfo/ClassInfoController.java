package com.jxrisk.app.features.masterdata.classinfo;

import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.masterdata.ClassNodeView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Master-data classification rule endpoints under {@code /api/v1/md/classes}.
 */
@RestController
@RequestMapping("/api/v1/md/classes")
public class ClassInfoController {

    private final ClassInfoService classInfoService;

    public ClassInfoController(ClassInfoService classInfoService) {
        this.classInfoService = classInfoService;
    }

    @GetMapping("/tree")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:view')")
    public ApiResponse<List<ClassNodeView>> tree(
            @RequestParam(value = "rootCode", required = false) String rootCode,
            HttpServletRequest request) {
        return ApiResponse.ok(classInfoService.getClassTree(rootCode),
                traceId(request), request.getRequestURI());
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:write')")
    public ApiResponse<ClassNodeView> create(@RequestBody ClassInfoService.ClassNodeRequest body,
                                             HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(classInfoService.createClass(body, operator),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:write')")
    public ApiResponse<ClassNodeView> update(@PathVariable("code") String code,
                                             @RequestBody ClassInfoService.ClassNodeRequest body,
                                             HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(classInfoService.updateClass(code, body, operator),
                traceId(request), request.getRequestURI());
    }

    @DeleteMapping("/{code}")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:write')")
    public ApiResponse<Map<String, Object>> delete(@PathVariable("code") String code,
                                                   HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(classInfoService.deleteClass(code, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{code}/rules")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:view')")
    public ApiResponse<ClassInfoService.ClassRulesView> rules(@PathVariable("code") String code,
                                                              HttpServletRequest request) {
        return ApiResponse.ok(classInfoService.getClassRules(code),
                traceId(request), request.getRequestURI());
    }

    @PutMapping("/{code}/rules")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:write')")
    public ApiResponse<ClassInfoService.ClassRulesView> saveRules(
            @PathVariable("code") String code,
            @RequestBody ClassInfoService.RuleUpdateRequest body,
            HttpServletRequest request) {
        String operator = CurrentUserContext.currentUserId();
        return ApiResponse.ok(classInfoService.saveClassRules(code, body, operator),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/{code}/mappings")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:view')")
    public ApiResponse<ClassInfoService.ClassMappingsView> mappings(
            @PathVariable("code") String code,
            @RequestParam(value = "userId", required = false) String userId,
            HttpServletRequest request) {
        return ApiResponse.ok(classInfoService.getClassMappings(code, userId),
                traceId(request), request.getRequestURI());
    }

    @GetMapping("/field-mappers")
    @PreAuthorize("hasRole('ADMIN') or hasAuthority('md:class:view')")
    public ApiResponse<List<ClassInfoRepository.FieldMapperRow>> fieldMappers(
            @RequestParam(value = "tableCode", required = false) String tableCode,
            HttpServletRequest request) {
        return ApiResponse.ok(classInfoService.getFieldMappers(tableCode),
                traceId(request), request.getRequestURI());
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
