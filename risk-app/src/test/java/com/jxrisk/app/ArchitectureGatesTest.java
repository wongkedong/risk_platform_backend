package com.jxrisk.app;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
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
