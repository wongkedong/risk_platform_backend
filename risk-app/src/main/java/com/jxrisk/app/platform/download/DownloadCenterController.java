package com.jxrisk.app.platform.download;

import com.jxrisk.app.platform.PlatformException;
import com.jxrisk.app.platform.auth.CurrentUserContext;
import com.jxrisk.ext.api.ApiResponse;
import com.jxrisk.ext.api.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Global download center endpoints: paginated aggregation of the current user's
 * async export tasks and download tasks, plus task cancellation.
 */
@RestController
@RequestMapping("/api/v1/platform/downloads")
public class DownloadCenterController {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 200;

    private final DownloadCenterRepository repository;

    public DownloadCenterController(DownloadCenterRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public ApiResponse<Map<String, Object>> list(
            @RequestParam(value = "page", required = false, defaultValue = "1") int page,
            @RequestParam(value = "pageSize", required = false, defaultValue = "10") int pageSize,
            @RequestParam(value = "size", required = false) Integer size,
            HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        int safePage = Math.max(1, page);
        int safeSize = normalizePageSize(size != null ? size : pageSize);
        List<DownloadCenterRepository.DownloadRecord> all = new ArrayList<>();
        all.addAll(repository.findExportTasks(userId));
        all.addAll(repository.findDownloadTasks(userId));
        all.sort(Comparator
                .comparing((DownloadCenterRepository.DownloadRecord r) -> r.createdAt() == null ? "" : r.createdAt())
                .reversed()
                .thenComparing(r -> r.taskId() == null ? "" : r.taskId()));
        int total = all.size();
        int fromIndex = Math.min((safePage - 1) * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);
        List<DownloadCenterRepository.DownloadRecord> pageRecords = List.copyOf(all.subList(fromIndex, toIndex));
        return ApiResponse.ok(pageBody(pageRecords, total, safePage, safeSize),
                traceId(request), request.getRequestURI());
    }

    @PostMapping("/{taskId}/cancel")
    public ApiResponse<Map<String, Object>> cancel(@PathVariable("taskId") String taskId,
                                                    HttpServletRequest request) {
        String userId = CurrentUserContext.currentUserId();
        boolean exportOwned = repository.findExportTaskOwner(taskId).map(userId::equals).orElse(false);
        boolean downloadOwned = repository.findDownloadTaskOwner(taskId).map(userId::equals).orElse(false);
        if (!exportOwned && !downloadOwned) {
            boolean existsForOtherUser = repository.findExportTaskOwner(taskId).isPresent()
                    || repository.findDownloadTaskOwner(taskId).isPresent();
            if (existsForOtherUser) {
                throw new PlatformException(ErrorCode.FORBIDDEN, "无权操作其他用户的下载任务");
            }
            throw new PlatformException(ErrorCode.INVALID_PARAMETER, "下载任务不存在: " + taskId);
        }
        boolean cancelled = false;
        if (exportOwned) {
            cancelled = repository.cancelExportTask(userId, taskId) > 0;
        } else {
            cancelled = repository.cancelDownloadTask(userId, taskId) > 0;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("taskId", taskId);
        body.put("cancelled", cancelled);
        body.put("status", "CANCELLED");
        return ApiResponse.ok(body, traceId(request), request.getRequestURI());
    }

    private static int normalizePageSize(int pageSize) {
        if (pageSize <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private static Map<String, Object> pageBody(List<DownloadCenterRepository.DownloadRecord> records,
                                                int total, int page, int pageSize) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("records", records);
        body.put("items", records);
        body.put("list", records);
        body.put("total", total);
        body.put("page", page);
        body.put("pageSize", pageSize);
        body.put("totalPages", total == 0 ? 0 : (int) Math.ceil((double) total / pageSize));
        return body;
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Trace-Id");
        return header == null || header.isBlank()
                ? UUID.randomUUID().toString().replace("-", "") : header;
    }
}
