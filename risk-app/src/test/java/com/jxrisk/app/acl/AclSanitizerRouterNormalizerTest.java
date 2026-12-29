package com.jxrisk.app.acl;

import com.jxrisk.app.acl.config.AclProperties;
import com.jxrisk.app.acl.fin.FinNodeRouter;
import com.jxrisk.app.acl.fin.FinProtocolNormalizer;
import com.jxrisk.app.acl.log.SensitiveLogSanitizer;
import com.jxrisk.app.platform.PlatformException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AclSanitizerRouterNormalizerTest {

    private final SensitiveLogSanitizer sanitizer = new SensitiveLogSanitizer();

    @Test
    void sanitizerMasksCredentialsHashesCurUserAndSummarizesPortIds() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("resource", "PRM_ST_0004_FXYZ_API");
        payload.put("password", "SuperSecret123!");
        payload.put("chanelPWD", "abc123");
        payload.put("curUser", Map.of("userName", "zhangsan", "realName", "Zhang San", "orgCode", "D01"));
        payload.put("port_ids", "P001,P002,P003,P004");
        payload.put("PORT_IDS", List.of("A1", "A2", "A3"));
        payload.put("nested", Map.of("token", "Bearer xyz"));

        String sanitized = sanitizer.sanitize(payload);
        assertThat(sanitized).doesNotContain("SuperSecret123!").doesNotContain("abc123")
                .doesNotContain("zhangsan").doesNotContain("Zhang San")
                .doesNotContain("P001,P002").doesNotContain("Bearer xyz");
        assertThat(sanitized).contains("\"password\":\"***\"");
        assertThat(sanitized).contains("userNameHash");
        assertThat(sanitized).contains("orgCode");
        assertThat(sanitized).contains("count=4,digest=");
        assertThat(sanitized).contains("count=3,digest=");

        Map<String, Object> sanitizedMap = sanitizer.sanitizeMap(payload);
        assertThat(sanitizedMap.get("password")).isEqualTo("***");
        assertThat(String.valueOf(sanitizedMap.get("port_ids"))).startsWith("count=4,digest=");
        @SuppressWarnings("unchecked")
        Map<String, Object> curUser = (Map<String, Object>) sanitizedMap.get("curUser");
        assertThat(curUser).containsKey("userNameHash").doesNotContainKey("realName");
    }

    @Test
    void protocolNormalizerHandlesSuccessContradictionAndUpstreamFailure() {
        FinProtocolNormalizer normalizer = new FinProtocolNormalizer(sanitizer);

        FinProtocolNormalizer.NormalizedFinResult ok = normalizer.normalize(
                "{\"status\":true,\"code\":\"0\",\"records\":2,\"root\":[{\"A\":1},{\"A\":2}],\"total\":2}");
        assertThat(ok.success()).isTrue();
        assertThat(ok.records()).isEqualTo(2);
        assertThat(ok.toResponseMap()).containsEntry("code", "0");

        FinProtocolNormalizer.NormalizedFinResult codeOnly = normalizer.normalize(
                "{\"code\":\"0\",\"data\":[{\"A\":1}]}");
        assertThat(codeOnly.success()).isTrue();
        assertThat(codeOnly.data()).hasSize(1);

        assertThatThrownBy(() -> normalizer.normalize("{\"status\":true,\"code\":\"1000\"}"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("40005"));

        assertThatThrownBy(() -> normalizer.normalize("{\"status\":false,\"code\":\"0\"}"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("40005"));

        assertThatThrownBy(() -> normalizer.normalize(
                "{\"status\":false,\"message\":\"fail\",\"msg_list\":[{\"message_content\":\"参数错误 password=abc\"}]}"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> {
                    assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("40002");
                    assertThat(ex.getMessage()).contains("参数错误");
                    assertThat(ex.getMessage()).doesNotContain("password=abc");
                });

        assertThatThrownBy(() -> normalizer.normalize("not-json"))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("40005"));
    }

    @Test
    void routerEnforcesOnlineHeavyIsolationAndConfiguredNodePools() {
        AclProperties properties = new AclProperties();
        properties.getFin().getOnline().setNodes(List.of("http://online-1:8000", "http://online-2:8000"));
        properties.getFin().getHeavy().setNodes(List.of("http://heavy-1:8001", "http://heavy-2:8001"));
        FinNodeRouter router = new FinNodeRouter(properties);

        FinNodeRouter.FinRoute online = router.route("/robot_tool/query_ind_libs", Map.of());
        assertThat(online.group()).isEqualTo(FinNodeRouter.FinGroup.ONLINE);
        assertThat(online.node()).startsWith("http://online-");
        assertThat(online.timeout()).isEqualTo(java.time.Duration.ofSeconds(30));

        assertThat(router.route("/robot_tool/query_ind_class", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.ONLINE);
        assertThat(router.route("/robot_tool/get_ind_params_dict", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.ONLINE);
        assertThat(router.route("/olap/get_olap_list", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.ONLINE);
        assertThat(router.route("/robot_tool/get_common_func_list", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.ONLINE);

        assertThat(router.route("/robot_tool/query_ind_libs", Map.of("is_async_export", true)).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);
        Map<String, Object> exportFlag = Map.of("paramMaps", Map.of("exportFlag", "1"));
        assertThat(router.route("/robot_tool/query_ind_libs", exportFlag).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);
        assertThat(router.route("/tool/run_method/stress_test_base", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);
        assertThat(router.route("/tool/run_method/stress_test", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);
        assertThat(router.route("/job/run_batch", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);
        assertThat(router.route("/unknown/unregistered", Map.of()).group())
                .isEqualTo(FinNodeRouter.FinGroup.HEAVY);

        assertThatThrownBy(() -> router.onlineRoute("/tool/run_method/stress_test_base", Map.of()))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("10001"));

        assertThat(router.stickyNode("http://worker-node:9000").replaceAll("/$", ""))
                .isEqualTo("http://worker-node:9000");

        AclProperties empty = new AclProperties();
        FinNodeRouter emptyRouter = new FinNodeRouter(empty);
        assertThatThrownBy(() -> emptyRouter.route("/robot_tool/query_ind_libs", Map.of()))
                .isInstanceOf(PlatformException.class)
                .satisfies(ex -> assertThat(((PlatformException) ex).errorCode().code()).isEqualTo("40001"));
    }
}
