package com.jxrisk.app.datamid.plugin;

import com.jxdatamid.plugin.etl.sample.JdbcChunkReaderPlugin;
import com.jxdatamid.spi.etl.EtlReaderSpi;
import com.jxdatamid.spi.model.PluginDescriptor;
import com.jxrisk.app.datamid.plugin.fixture.ExternalFixtureReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DualSourcePluginManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsBuiltinPluginsFromClasspath() {
        Path pluginDir = tempDir.resolve("plugins");
        try (DualSourcePluginManager manager = new DualSourcePluginManager(pluginDir)) {
            List<PluginDescriptor> descriptors = manager.load();
            assertThat(descriptors).extracting(PluginDescriptor::pluginId)
                    .contains("MYSQL", "CLICKHOUSE", "POSTGRESQL",
                            JdbcChunkReaderPlugin.READER_ID,
                            "dwd-ast-info-processor",
                            "clickhouse-idempotent-writer");
            assertThat(manager.findReader(JdbcChunkReaderPlugin.READER_ID)).isPresent();
            assertThat(descriptors.stream()
                    .filter(d -> d.pluginId().equals(JdbcChunkReaderPlugin.READER_ID))
                    .findFirst().orElseThrow().sourceType())
                    .isEqualTo(PluginDescriptor.SourceType.BUILTIN);
        }
    }

    @Test
    void loadsExternalJarSortedByNameWithChildFirstIsolation() throws Exception {
        Path pluginDir = Files.createDirectories(tempDir.resolve("plugins"));
        Path externalJar = pluginDir.resolve("a-external-reader.jar");
        writeJar(externalJar, Map.of(
                "META-INF/services/com.jxdatamid.spi.etl.EtlReaderSpi",
                (ExternalFixtureReader.class.getName() + "\n").getBytes(StandardCharsets.UTF_8),
                ExternalFixtureReader.class.getName().replace('.', '/') + ".class",
                readClassBytes(ExternalFixtureReader.class)));

        try (DualSourcePluginManager manager = new DualSourcePluginManager(pluginDir)) {
            List<PluginDescriptor> descriptors = manager.load();
            PluginDescriptor external = descriptors.stream()
                    .filter(d -> d.pluginId().equals(ExternalFixtureReader.ID))
                    .findFirst().orElseThrow();
            assertThat(external.sourceType()).isEqualTo(PluginDescriptor.SourceType.EXTERNAL_JAR);
            assertThat(external.artifactLocation()).isEqualTo(externalJar.toAbsolutePath().toString());
            assertThat(manager.findReader(ExternalFixtureReader.ID)).isPresent();
        }

        ClassLoader parent = DualSourcePluginManagerTest.class.getClassLoader();
        try (PluginIsolatedClassLoader loader = new PluginIsolatedClassLoader(externalJar, parent)) {
            Class<?> spiFromChild = loader.loadClass(EtlReaderSpi.class.getName());
            assertThat(spiFromChild).isSameAs(EtlReaderSpi.class);
            assertThat(loader.loadClass(String.class.getName())).isSameAs(String.class);
            Class<?> pluginClass = loader.loadClass(ExternalFixtureReader.class.getName());
            assertThat(pluginClass.getClassLoader()).isSameAs(loader);
            assertThat(pluginClass).isNotSameAs(ExternalFixtureReader.class);
            assertThat(PluginIsolatedClassLoader.isParentFirst("com.jxdatamid.spi.etl.EtlReaderSpi")).isTrue();
            assertThat(PluginIsolatedClassLoader.isParentFirst("org.slf4j.Logger")).isTrue();
            assertThat(PluginIsolatedClassLoader.isParentFirst("com.jxdatamid.plugin.etl.sample.JdbcChunkReaderPlugin")).isFalse();
        }
    }

    @Test
    void duplicatePluginIdJarIsBlockedWithConflictPaths() throws Exception {
        Path pluginDir = Files.createDirectories(tempDir.resolve("plugins"));
        Path duplicateJar = pluginDir.resolve("duplicate-sample-reader.jar");
        String provider = "com.jxdatamid.plugin.etl.sample.JdbcChunkReaderPlugin";
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("META-INF/services/com.jxdatamid.spi.etl.EtlReaderSpi",
                (provider + "\n").getBytes(StandardCharsets.UTF_8));
        entries.put(provider.replace('.', '/') + ".class", readClassBytes(JdbcChunkReaderPlugin.class));
        writeJar(duplicateJar, entries);

        try (DualSourcePluginManager manager = new DualSourcePluginManager(pluginDir)) {
            assertThatThrownBy(manager::load)
                    .isInstanceOf(DualSourcePluginManager.PluginConflictException.class)
                    .satisfies(ex -> {
                        DualSourcePluginManager.PluginConflictException conflict =
                                (DualSourcePluginManager.PluginConflictException) ex;
                        assertThat(conflict.pluginId()).isEqualTo(JdbcChunkReaderPlugin.READER_ID);
                        assertThat(conflict.secondLocation())
                                .isEqualTo(duplicateJar.toAbsolutePath().normalize().toString());
                        assertThat(conflict.getMessage())
                                .contains(duplicateJar.toAbsolutePath().normalize().toString())
                                .contains(JdbcChunkReaderPlugin.READER_ID)
                                .contains("conflicts");
                    });
        }
    }

    @Test
    void twoExternalJarsWithSamePluginIdConflictWithEachOther() throws Exception {
        Path pluginDir = Files.createDirectories(tempDir.resolve("plugins"));
        byte[] service = ("com.jxrisk.app.datamid.plugin.fixture.ExternalFixtureReader\n")
                .getBytes(StandardCharsets.UTF_8);
        byte[] classBytes = readClassBytes(ExternalFixtureReader.class);
        Map<String, byte[]> entries = new LinkedHashMap<>();
        entries.put("META-INF/services/com.jxdatamid.spi.etl.EtlReaderSpi", service);
        entries.put("com/jxrisk/app/datamid/plugin/fixture/ExternalFixtureReader.class", classBytes);
        Path jarA = pluginDir.resolve("a.jar");
        Path jarB = pluginDir.resolve("b.jar");
        writeJar(jarA, entries);
        writeJar(jarB, entries);

        try (DualSourcePluginManager manager = new DualSourcePluginManager(pluginDir)) {
            assertThatThrownBy(manager::load)
                    .isInstanceOf(DualSourcePluginManager.PluginConflictException.class)
                    .hasMessageContaining(jarA.toAbsolutePath().normalize().toString())
                    .hasMessageContaining(jarB.toAbsolutePath().normalize().toString());
        }
    }

    private static byte[] readClassBytes(Class<?> type) throws Exception {
        String resource = type.getName().replace('.', '/') + ".class";
        try (InputStream in = type.getClassLoader().getResourceAsStream(resource)) {
            assertThat(in).as("class resource " + resource).isNotNull();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            in.transferTo(out);
            return out.toByteArray();
        }
    }

    private static void writeJar(Path jarPath, Map<String, byte[]> entries) throws Exception {
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jarPath))) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                JarEntry jarEntry = new JarEntry(entry.getKey());
                out.putNextEntry(jarEntry);
                out.write(entry.getValue());
                out.closeEntry();
            }
        }
    }
}
