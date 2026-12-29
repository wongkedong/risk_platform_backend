package com.jxrisk.app;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Architecture gates (Task 1):
 * 1) datamid-spi purity (no framework/JDBC/Jackson dependencies, no framework annotations);
 * 2) zero financial business vocabulary inside datamid-spi;
 * 3) zero legacy package imports across all modules;
 * 4) unidirectional module dependencies inside risk-app + Spring Modulith cycle verification.
 */
class ArchitectureGatesTest {

    private static final String SPI_PACKAGE = "com.jxdatamid.spi..";
    private static final String FEATURES_PACKAGE_PREFIX = "com.jxrisk.app.features.";
    private static final String PLATFORM_PACKAGE_PREFIX = "com.jxrisk.app.platform.";
    private static final Set<String> FORBIDDEN_CROSS_SLICE_PACKAGES =
            Set.of("internal", "repository", "infrastructure", "controller");
    private static final List<String> FORBIDDEN_BUSINESS_WORDS =
            List.of("portfolio", "limit", "stresstest", "fivelevel", "risk", "brinson", "campisi");
    private static final List<String> LEGACY_PACKAGES =
            List.of("com.jixu", "com.joyintech", "com.cebwm");

    @Test
    void spiMustOnlyDependOnJdkSlf4jAndItself() {
        JavaClasses spiClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxdatamid.spi");

        assertTrue(spiClasses.size() > 0, "datamid-spi classes must be on the test classpath");

        classes().that().resideInAPackage(SPI_PACKAGE)
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("java..", "javax..", "com.jxdatamid.spi..", "org.slf4j..")
                .check(spiClasses);
    }

    @Test
    void spiMustNotUseSqlTypesOrFrameworkAnnotations() {
        JavaClasses spiClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxdatamid.spi");

        noClasses().that().resideInAPackage(SPI_PACKAGE)
                .should().dependOnClassesThat()
                .resideInAnyPackage("java.sql..", "javax.sql..")
                .check(spiClasses);

        noClasses().that().resideInAPackage(SPI_PACKAGE)
                .should().beAnnotatedWith("org.springframework.stereotype.Component")
                .check(spiClasses);
    }

    @Test
    void spiMustNotContainForbiddenBusinessWords() {
        List<String> violations = new ArrayList<>();
        JavaClasses spiClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxdatamid.spi");
        spiClasses.forEach(javaClass -> {
            checkWord(violations, javaClass.getName(), javaClass.getSimpleName());
            javaClass.getFields().forEach(field -> checkWord(violations, javaClass.getName(), field.getName()));
            javaClass.getMethods().forEach(method -> checkWord(violations, javaClass.getName(), method.getName()));
            javaClass.getEnclosingClass().ifPresent(enclosing ->
                    checkWord(violations, javaClass.getName(), enclosing.getSimpleName()));
        });
        assertTrue(violations.isEmpty(), "datamid-spi 命中禁用金融业务词: " + violations);
    }

    @Test
    void pluginsMustNotDependOnSpringOrLegacyPackages() {
        JavaClasses pluginClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxdatamid.plugin");
        if (pluginClasses.isEmpty()) {
            return;
        }
        noClasses().that().resideInAnyPackage("com.jxdatamid.plugin..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("org.springframework..", "com.jixu..", "com.joyintech..", "com.cebwm..")
                .check(pluginClasses);
    }

    @Test
    void repositoryMustNotReferenceLegacyPackages() throws IOException {
        List<String> violations = new ArrayList<>();
        Path repoRoot = resolveRepoRoot();
        for (String module : List.of("datamid-spi", "datamid-plugins", "risk-ext-api", "risk-app")) {
            Path sourceRoot = repoRoot.resolve(module).resolve("src").resolve("main").resolve("java");
            if (!Files.isDirectory(sourceRoot)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(sourceRoot)) {
                for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                    for (String legacy : LEGACY_PACKAGES) {
                        if (Files.readString(file, StandardCharsets.UTF_8).contains(legacy)) {
                            violations.add(file + " references " + legacy);
                        }
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(), "检测到旧包名引用: " + violations);
    }

    @Test
    void platformInternalPackagesMustStayUnidirectional() {
        JavaClasses appClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxrisk.app");

        noClasses().that().resideInAPackage("com.jxrisk.app.platform..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.jxrisk.app.datamid..", "com.jxrisk.app.acl..",
                        "com.jxrisk.app.features..")
                .allowEmptyShould(true)
                .check(appClasses);

        noClasses().that().resideInAPackage("com.jxrisk.app.datamid..")
                .should().dependOnClassesThat()
                .resideInAnyPackage("com.jxrisk.app.acl..", "com.jxrisk.app.features..")
                .allowEmptyShould(true)
                .check(appClasses);

        noClasses().that().resideInAnyPackage("com.jxrisk.app.platform..", "com.jxrisk.app.datamid..",
                        "com.jxrisk.app.acl..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.jxrisk.app.features..")
                .allowEmptyShould(true)
                .check(appClasses);

        noClasses().that().resideInAPackage("com.jxrisk.app.acl..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.jxrisk.app.features..")
                .allowEmptyShould(true)
                .check(appClasses);
    }

    @Test
    void springModulithMustVerifyNoModuleCycles() {
        ApplicationModules modules = ApplicationModules.of(RiskPlatformApplication.class);
        modules.verify();
    }

    @Test
    void verticalSlicesMustRespectIsolationBoundaries() {
        JavaClasses appClasses = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.jxrisk.app");

        List<String> violations = verticalSliceViolations(appClasses);
        assertTrue(violations.isEmpty(), "检测到垂直切片边界违规: " + violations);
    }

    /**
     * T3A-1-03: simulates forbidden imports (features.masterdata -> features.integration,
     * cross-slice internal/repository access and platform -> features.*) and asserts the
     * vertical-slice gate reports every violation.
     */
    @Test
    void verticalSliceGateDetectsSimulatedForbiddenImports() throws Exception {
        Path workDir = Files.createTempDirectory("jx-arch-gate-fixture-");
        try {
            Path sourceDir = workDir.resolve("src");
            Path classesDir = workDir.resolve("classes");
            Files.createDirectories(classesDir);
            List<Path> sources = List.of(
                    writeSource(sourceDir, "com/jxrisk/app/features/integration/internal/IntegrationInternal.java",
                            """
                            package com.jxrisk.app.features.integration.internal;
                            public class IntegrationInternal {
                            }
                            """),
                    writeSource(sourceDir, "com/jxrisk/app/features/masterdata/internal/MasterDataInternal.java",
                            """
                            package com.jxrisk.app.features.masterdata.internal;
                            public class MasterDataInternal {
                                public com.jxrisk.app.features.integration.internal.IntegrationInternal leaked;
                            }
                            """),
                    writeSource(sourceDir, "com/jxrisk/app/features/asset/repository/AssetRepositorySecret.java",
                            """
                            package com.jxrisk.app.features.asset.repository;
                            public class AssetRepositorySecret {
                            }
                            """),
                    writeSource(sourceDir, "com/jxrisk/app/features/portfolio/repository/PortfolioRepositoryFixture.java",
                            """
                            package com.jxrisk.app.features.portfolio.repository;
                            public class PortfolioRepositoryFixture {
                                public com.jxrisk.app.features.asset.repository.AssetRepositorySecret leaked;
                            }
                            """),
                    writeSource(sourceDir, "com/jxrisk/app/platform/fixture/PlatformFixture.java",
                            """
                            package com.jxrisk.app.platform.fixture;
                            public class PlatformFixture {
                                public com.jxrisk.app.features.integration.internal.IntegrationInternal leaked;
                            }
                            """));
            compileFixtures(classesDir, sources);

            JavaClasses fixtureClasses = new ClassFileImporter().importPath(classesDir);
            List<String> violations = verticalSliceViolations(fixtureClasses);
            assertTrue(violations.stream().anyMatch(v -> v.contains("MasterDataInternal")
                            && v.contains("features.masterdata must not depend on features.integration")),
                    "应检出 masterdata -> integration 违规，实际: " + violations);
            assertTrue(violations.stream().anyMatch(v -> v.contains("PortfolioRepositoryFixture")
                            && v.contains("cross-slice access to repository")),
                    "应检出跨切片 repository 违规，实际: " + violations);
            assertTrue(violations.stream().anyMatch(v -> v.contains("PlatformFixture")
                            && v.contains("platform must not depend on features")),
                    "应检出 platform -> features 违规，实际: " + violations);
        } finally {
            deleteRecursively(workDir);
        }
    }

    private static List<String> verticalSliceViolations(JavaClasses classes) {
        Set<String> violations = new LinkedHashSet<>();
        for (JavaClass source : classes) {
            String sourcePackage = source.getPackageName();
            boolean sourceInPlatform = sourcePackage.startsWith(PLATFORM_PACKAGE_PREFIX);
            String sourceSlice = sliceOf(sourcePackage);
            if (!sourceInPlatform && sourceSlice == null) {
                continue;
            }
            for (Dependency dependency : source.getDirectDependenciesFromSelf()) {
                JavaClass target = dependency.getTargetClass();
                String targetPackage = target.getPackageName();
                if (sourceInPlatform && targetPackage.startsWith(FEATURES_PACKAGE_PREFIX)) {
                    violations.add(source.getName() + " -> " + target.getName()
                            + " (platform must not depend on features)");
                }
                if (sourceSlice == null || !targetPackage.startsWith(FEATURES_PACKAGE_PREFIX)) {
                    continue;
                }
                String targetSlice = sliceOf(targetPackage);
                if (targetSlice == null || targetSlice.equals(sourceSlice)) {
                    continue;
                }
                if ("masterdata".equals(sourceSlice) && "integration".equals(targetSlice)) {
                    violations.add(source.getName() + " -> " + target.getName()
                            + " (features.masterdata must not depend on features.integration)");
                    continue;
                }
                String remainder = targetPackage.substring((FEATURES_PACKAGE_PREFIX + targetSlice).length());
                if (remainder.startsWith(".")) {
                    String firstSegment = remainder.substring(1);
                    int dot = firstSegment.indexOf('.');
                    if (dot >= 0) {
                        firstSegment = firstSegment.substring(0, dot);
                    }
                    if (FORBIDDEN_CROSS_SLICE_PACKAGES.contains(firstSegment)) {
                        violations.add(source.getName() + " -> " + target.getName()
                                + " (cross-slice access to " + firstSegment + " package)");
                    }
                }
            }
        }
        return List.copyOf(violations);
    }

    private static String sliceOf(String packageName) {
        if (packageName == null || !packageName.startsWith(FEATURES_PACKAGE_PREFIX)) {
            return null;
        }
        String remainder = packageName.substring(FEATURES_PACKAGE_PREFIX.length());
        if (remainder.isEmpty()) {
            return null;
        }
        int dot = remainder.indexOf('.');
        return dot < 0 ? remainder : remainder.substring(0, dot);
    }

    private static Path writeSource(Path sourceDir, String relativePath, String content) throws IOException {
        Path file = sourceDir.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static void compileFixtures(Path classesDir, List<Path> sources) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertTrue(compiler != null, "JDK JavaCompiler is required for architecture gate fixture compilation");
        List<String> args = new ArrayList<>();
        args.add("-d");
        args.add(classesDir.toString());
        for (Path source : sources) {
            args.add(source.toString());
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int exitCode = compiler.run(null, null, errors, args.toArray(String[]::new));
        assertTrue(exitCode == 0,
                "架构门禁模拟类编译失败: " + errors.toString(Charset.defaultCharset()));
    }

    private static void deleteRecursively(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // best effort temp cleanup
                }
            });
        } catch (IOException ignored) {
            // best effort temp cleanup
        }
    }

    private static void checkWord(List<String> violations, String className, String identifier) {
        if (identifier == null) {
            return;
        }
        String lower = identifier.toLowerCase(Locale.ROOT);
        for (String word : FORBIDDEN_BUSINESS_WORDS) {
            if (lower.contains(word)) {
                violations.add(className + "#" + identifier + " contains '" + word + "'");
            }
        }
    }

    private static Path resolveRepoRoot() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path candidate = current;
        for (int i = 0; i < 3; i++) {
            if (Files.exists(candidate.resolve("datamid-spi").resolve("pom.xml"))) {
                return candidate;
            }
            candidate = candidate.getParent();
            if (candidate == null) {
                break;
            }
        }
        return current.getParent() == null ? current : current.getParent();
    }
}
