package com.jxrisk.app.datamid.plugin;

import com.jxdatamid.spi.dialect.DataSourceDialectSpi;
import com.jxdatamid.spi.etl.EtlProcessorSpi;
import com.jxdatamid.spi.etl.EtlReaderSpi;
import com.jxdatamid.spi.etl.EtlWholeTaskSpi;
import com.jxdatamid.spi.etl.EtlWriterSpi;
import com.jxdatamid.spi.executor.ModelExecutorSpi;
import com.jxdatamid.spi.infra.DistributedLockSpi;
import com.jxdatamid.spi.infra.ResultCacheSpi;
import com.jxdatamid.spi.infra.TaskQueueSpi;
import com.jxdatamid.spi.model.PluginDescriptor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Dual-source plugin manager: loads classpath built-in plugins first, then scans
 * {@code ${jxdatamid.plugin-dir:./plugins}/*.jar} in file-name order with child-first isolation.
 * Duplicate {@code pluginId} values are blocked with a {@link PluginConflictException}.
 */
public class DualSourcePluginManager implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(DualSourcePluginManager.class);

    public static final String PLUGIN_DIR_PROPERTY = "jxdatamid.plugin-dir";
    public static final String DEFAULT_PLUGIN_DIR = "./plugins";

    private static final Map<String, ServiceType<?>> SERVICE_TYPES = buildServiceTypes();

    private final Path pluginDir;
    private final ClassLoader parent;

    private final Map<String, RegisteredPlugin> registry = new LinkedHashMap<>();
    private final List<PluginDescriptor> descriptors = new ArrayList<>();
    private final Map<String, DataSourceDialectSpi> dialects = new LinkedHashMap<>();
    private final Map<String, EtlReaderSpi> readers = new LinkedHashMap<>();
    private final Map<String, EtlProcessorSpi> processors = new LinkedHashMap<>();
    private final Map<String, EtlWriterSpi> writers = new LinkedHashMap<>();
    private final Map<String, EtlWholeTaskSpi> wholeTasks = new LinkedHashMap<>();
    private final Map<String, ModelExecutorSpi> modelExecutors = new LinkedHashMap<>();
    private final List<PluginIsolatedClassLoader> externalLoaders = new ArrayList<>();

    private boolean loaded;

    public DualSourcePluginManager() {
        this(Paths.get(System.getProperty(PLUGIN_DIR_PROPERTY, DEFAULT_PLUGIN_DIR)));
    }

    public DualSourcePluginManager(Path pluginDir) {
        this(pluginDir, DualSourcePluginManager.class.getClassLoader());
    }

    public DualSourcePluginManager(String pluginDir) {
        this(Paths.get(pluginDir == null || pluginDir.isBlank() ? DEFAULT_PLUGIN_DIR : pluginDir));
    }

    public DualSourcePluginManager(Path pluginDir, ClassLoader parent) {
        this.pluginDir = pluginDir == null ? Paths.get(DEFAULT_PLUGIN_DIR) : pluginDir;
        this.parent = parent == null ? DualSourcePluginManager.class.getClassLoader() : parent;
    }

    private static Map<String, ServiceType<?>> buildServiceTypes() {
        Map<String, ServiceType<?>> map = new LinkedHashMap<>();
        map.put(DataSourceDialectSpi.class.getName(),
                new ServiceType<>(DataSourceDialectSpi.class, PluginDescriptor.PluginKind.DIALECT));
        map.put(EtlReaderSpi.class.getName(),
                new ServiceType<>(EtlReaderSpi.class, PluginDescriptor.PluginKind.SOURCE_READER));
        map.put(EtlProcessorSpi.class.getName(),
                new ServiceType<>(EtlProcessorSpi.class, PluginDescriptor.PluginKind.PROCESSOR));
        map.put(EtlWriterSpi.class.getName(),
                new ServiceType<>(EtlWriterSpi.class, PluginDescriptor.PluginKind.SINK_WRITER));
        map.put(EtlWholeTaskSpi.class.getName(),
                new ServiceType<>(EtlWholeTaskSpi.class, PluginDescriptor.PluginKind.ETL_WHOLE_TASK));
        map.put(ModelExecutorSpi.class.getName(),
                new ServiceType<>(ModelExecutorSpi.class, PluginDescriptor.PluginKind.MODEL_EXECUTOR));
        map.put(ResultCacheSpi.class.getName(),
                new ServiceType<>(ResultCacheSpi.class, PluginDescriptor.PluginKind.CACHE));
        map.put(TaskQueueSpi.class.getName(),
                new ServiceType<>(TaskQueueSpi.class, PluginDescriptor.PluginKind.QUEUE));
        map.put(DistributedLockSpi.class.getName(),
                new ServiceType<>(DistributedLockSpi.class, PluginDescriptor.PluginKind.LOCK));
        return Map.copyOf(map);
    }

    public synchronized List<PluginDescriptor> load() {
        if (loaded) {
            return List.copyOf(descriptors);
        }
        try {
            loadBuiltins();
            loadExternalJarPlugins();
            loaded = true;
            return List.copyOf(descriptors);
        } catch (RuntimeException ex) {
            closeExternalLoaders();
            throw ex;
        }
    }

    public List<PluginDescriptor> loadAll() {
        return load();
    }

    public synchronized void reload() {
        closeExternalLoaders();
        registry.clear();
        descriptors.clear();
        dialects.clear();
        readers.clear();
        processors.clear();
        writers.clear();
        wholeTasks.clear();
        modelExecutors.clear();
        loaded = false;
        load();
    }

    private void loadBuiltins() {
        for (ServiceType<?> serviceType : SERVICE_TYPES.values()) {
            ServiceLoader<?> serviceLoader = ServiceLoader.load(serviceType.type(), parent);
            for (Object instance : serviceLoader) {
                String pluginId = resolvePluginId(instance, serviceType.kind());
                String version = resolveVersion(instance.getClass(), "builtin");
                String location = resolveLocation(instance.getClass(), "classpath:" + instance.getClass().getName());
                PluginDescriptor descriptor = descriptor(
                        pluginId, instance.getClass(), version,
                        PluginDescriptor.SourceType.BUILTIN, location, "builtin",
                        serviceType.kind());
                register(descriptor, instance, serviceType.kind());
            }
        }
    }

    private void loadExternalJarPlugins() {
        if (!Files.isDirectory(pluginDir)) {
            return;
        }
        List<Path> jars = new ArrayList<>();
        try (Stream<Path> stream = Files.list(pluginDir)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".jar"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .forEach(jars::add);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to scan plugin directory " + pluginDir + ": " + ex.getMessage(), ex);
        }
        for (Path jarPath : jars) {
            loadExternalJar(jarPath);
        }
    }

    private void loadExternalJar(Path jarPath) {
        String absoluteLocation = jarPath.toAbsolutePath().normalize().toString();
        PluginIsolatedClassLoader loader = new PluginIsolatedClassLoader(jarPath, parent);
        boolean keepLoader = false;
        try (JarFile jarFile = new JarFile(jarPath.toFile())) {
            Map<String, List<String>> providersByService = readServiceProviders(jarFile);
            if (providersByService.isEmpty()) {
                return;
            }
            int loadedCount = 0;
            for (Map.Entry<String, List<String>> entry : providersByService.entrySet()) {
                ServiceType<?> serviceType = SERVICE_TYPES.get(entry.getKey());
                if (serviceType == null) {
                    continue;
                }
                for (String providerName : entry.getValue()) {
                    Object instance = instantiate(providerName, serviceType.type(), loader);
                    String pluginId = resolvePluginId(instance, serviceType.kind());
                    String version = resolveVersion(instance.getClass(), versionFromJar(jarFile, "1.0.0"));
                    PluginDescriptor descriptor = descriptor(
                            pluginId, instance.getClass(), version,
                            PluginDescriptor.SourceType.EXTERNAL_JAR, absoluteLocation,
                            "external", serviceType.kind());
                    register(descriptor, instance, serviceType.kind());
                    loadedCount++;
                }
            }
            keepLoader = loadedCount > 0;
        } catch (PluginConflictException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to load plugin jar " + absoluteLocation + ": " + ex.getMessage(), ex);
        } finally {
            if (keepLoader) {
                externalLoaders.add(loader);
            } else {
                closeQuietly(loader);
            }
        }
    }

    private Map<String, List<String>> readServiceProviders(JarFile jarFile) throws IOException {
        Map<String, List<String>> result = new LinkedHashMap<>();
        Enumeration<JarEntry> entries = jarFile.entries();
        while (entries.hasMoreElements()) {
            JarEntry entry = entries.nextElement();
            if (entry.isDirectory()) {
                continue;
            }
            String name = entry.getName();
            if (!name.startsWith("META-INF/services/")) {
                continue;
            }
            String serviceName = name.substring("META-INF/services/".length());
            if (!SERVICE_TYPES.containsKey(serviceName)) {
                continue;
            }
            List<String> providers = new ArrayList<>();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(jarFile.getInputStream(entry), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    int comment = line.indexOf('#');
                    String value = (comment >= 0 ? line.substring(0, comment) : line).trim();
                    if (!value.isEmpty()) {
                        providers.add(value);
                    }
                }
            }
            result.put(serviceName, providers);
        }
        return result;
    }

    private String versionFromJar(JarFile jarFile, String fallback) {
        JarEntry props = jarFile.getJarEntry("META-INF/jxdatamid-plugin.properties");
        if (props == null) {
            return fallback;
        }
        java.util.Properties properties = new java.util.Properties();
        try (InputStreamReader reader = new InputStreamReader(
                jarFile.getInputStream(props), StandardCharsets.UTF_8)) {
            properties.load(reader);
            String version = properties.getProperty("pluginVersion", properties.getProperty("version"));
            return version == null || version.isBlank() ? fallback : version.trim();
        } catch (IOException ex) {
            return fallback;
        }
    }

    private Object instantiate(String providerName, Class<?> serviceType, ClassLoader loader) {
        try {
            Class<?> clazz = Class.forName(providerName, true, loader);
            if (!serviceType.isAssignableFrom(clazz)) {
                throw new IllegalStateException("Provider " + providerName + " does not implement " + serviceType.getName());
            }
            Constructor<?> constructor = clazz.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (PluginConflictException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Failed to instantiate plugin provider " + providerName + ": " + ex.getMessage(), ex);
        }
    }

    private void register(PluginDescriptor descriptor, Object instance, PluginDescriptor.PluginKind kind) {
        String pluginId = descriptor.pluginId();
        RegisteredPlugin existing = registry.get(pluginId);
        if (existing != null) {
            String message = "Plugin conflict blocked: pluginId='" + pluginId + "'"
                    + " already loaded from [" + existing.descriptor().artifactLocation()
                    + " version=" + existing.descriptor().pluginVersion() + "]"
                    + " conflicts with [" + descriptor.artifactLocation()
                    + " version=" + descriptor.pluginVersion() + "]";
            log.error(message);
            throw new PluginConflictException(
                    pluginId,
                    existing.descriptor().artifactLocation(), existing.descriptor().pluginVersion(),
                    descriptor.artifactLocation(), descriptor.pluginVersion(),
                    message);
        }
        RegisteredPlugin registered = new RegisteredPlugin(descriptor, instance, kind);
        registry.put(pluginId, registered);
        descriptors.add(descriptor);
        switch (kind) {
            case DIALECT -> dialects.put(pluginId, (DataSourceDialectSpi) instance);
            case SOURCE_READER -> readers.put(pluginId, (EtlReaderSpi) instance);
            case PROCESSOR -> processors.put(pluginId, (EtlProcessorSpi) instance);
            case SINK_WRITER -> writers.put(pluginId, (EtlWriterSpi) instance);
            case ETL_WHOLE_TASK -> wholeTasks.put(pluginId, (EtlWholeTaskSpi) instance);
            case MODEL_EXECUTOR -> modelExecutors.put(pluginId, (ModelExecutorSpi) instance);
            default -> {
                // cache/queue/lock/other are registered in the generic registry only
            }
        }
    }

    private PluginDescriptor descriptor(String pluginId,
                                        Class<?> clazz,
                                        String version,
                                        PluginDescriptor.SourceType sourceType,
                                        String location,
                                        String provider,
                                        PluginDescriptor.PluginKind kind) {
        Map<String, Object> capabilities = new LinkedHashMap<>();
        capabilities.put("className", clazz.getName());
        return new PluginDescriptor(
                pluginId,
                pluginId,
                version,
                "1.0",
                kind,
                provider,
                clazz.getName(),
                sourceType,
                location,
                null,
                0,
                List.of(),
                capabilities,
                true);
    }

    private String resolvePluginId(Object instance, PluginDescriptor.PluginKind kind) {
        String id = switch (kind) {
            case DIALECT -> ((DataSourceDialectSpi) instance).supportedType() == null
                    ? null : ((DataSourceDialectSpi) instance).supportedType().name();
            case SOURCE_READER -> ((EtlReaderSpi) instance).readerId();
            case PROCESSOR -> ((EtlProcessorSpi) instance).processorId();
            case SINK_WRITER -> ((EtlWriterSpi) instance).writerId();
            case ETL_WHOLE_TASK -> ((EtlWholeTaskSpi) instance).taskId();
            case MODEL_EXECUTOR -> ((ModelExecutorSpi) instance).supportedEngineType() == null
                    ? null : ((ModelExecutorSpi) instance).supportedEngineType().name();
            default -> instance.getClass().getSimpleName();
        };
        if (id == null || id.isBlank()) {
            id = instance.getClass().getSimpleName();
        }
        return id.trim();
    }

    private String resolveVersion(Class<?> clazz, String fallback) {
        Package pkg = clazz.getPackage();
        String version = pkg == null ? null : pkg.getImplementationVersion();
        return version == null || version.isBlank() ? fallback : version;
    }

    private String resolveLocation(Class<?> clazz, String fallback) {
        try {
            CodeSource codeSource = clazz.getProtectionDomain() == null
                    ? null : clazz.getProtectionDomain().getCodeSource();
            URL location = codeSource == null ? null : codeSource.getLocation();
            if (location != null) {
                try {
                    return Paths.get(location.toURI()).toAbsolutePath().normalize().toString();
                } catch (URISyntaxException | IllegalArgumentException ex) {
                    return location.toString();
                }
            }
        } catch (SecurityException ignored) {
            // fall through to class name fallback
        }
        return fallback;
    }

    public List<PluginDescriptor> descriptors() {
        load();
        return List.copyOf(descriptors);
    }

    public List<PluginDescriptor> getDescriptors() {
        return descriptors();
    }

    public List<PluginDescriptor> plugins() {
        return descriptors();
    }

    public Optional<Object> findPlugin(String pluginId) {
        load();
        RegisteredPlugin plugin = registry.get(pluginId);
        return plugin == null ? Optional.empty() : Optional.of(plugin.instance());
    }

    public Optional<EtlReaderSpi> findReader(String readerId) {
        load();
        return Optional.ofNullable(readers.get(readerId));
    }

    public EtlReaderSpi requireReader(String readerId) {
        return findReader(readerId)
                .orElseThrow(() -> new IllegalStateException("ETL reader plugin not found: " + readerId));
    }

    public Optional<EtlProcessorSpi> findProcessor(String processorId) {
        load();
        return Optional.ofNullable(processors.get(processorId));
    }

    public EtlProcessorSpi requireProcessor(String processorId) {
        return findProcessor(processorId)
                .orElseThrow(() -> new IllegalStateException("ETL processor plugin not found: " + processorId));
    }

    public Optional<EtlWriterSpi> findWriter(String writerId) {
        load();
        return Optional.ofNullable(writers.get(writerId));
    }

    public EtlWriterSpi requireWriter(String writerId) {
        return findWriter(writerId)
                .orElseThrow(() -> new IllegalStateException("ETL writer plugin not found: " + writerId));
    }

    public Optional<DataSourceDialectSpi> findDialect(String dialectId) {
        load();
        return Optional.ofNullable(dialects.get(dialectId));
    }

    public List<DataSourceDialectSpi> dialects() {
        load();
        return List.copyOf(dialects.values());
    }

    public List<EtlReaderSpi> readers() {
        load();
        return List.copyOf(readers.values());
    }

    public List<EtlProcessorSpi> processors() {
        load();
        return List.copyOf(processors.values());
    }

    public List<EtlWriterSpi> writers() {
        load();
        return List.copyOf(writers.values());
    }

    public List<EtlWholeTaskSpi> wholeTasks() {
        load();
        return List.copyOf(wholeTasks.values());
    }

    public List<ModelExecutorSpi> modelExecutors() {
        load();
        return List.copyOf(modelExecutors.values());
    }

    public Path pluginDir() {
        return pluginDir;
    }

    public boolean hasPlugin(String pluginId) {
        load();
        return registry.containsKey(pluginId);
    }

    @Override
    public synchronized void close() {
        closeExternalLoaders();
    }

    private void closeExternalLoaders() {
        for (PluginIsolatedClassLoader loader : externalLoaders) {
            closeQuietly(loader);
        }
        externalLoaders.clear();
    }

    private static void closeQuietly(PluginIsolatedClassLoader loader) {
        try {
            loader.close();
        } catch (IOException ignored) {
            // best effort
        }
    }

    private record ServiceType<T>(Class<T> type, PluginDescriptor.PluginKind kind) {
    }

    private record RegisteredPlugin(PluginDescriptor descriptor, Object instance,
                                    PluginDescriptor.PluginKind kind) {
    }

    /**
     * Raised when an external plugin reuses an existing pluginId. Loading is blocked; the
     * message and accessors include both conflicting locations and versions.
     */
    public static class PluginConflictException extends RuntimeException {

        private final String pluginId;
        private final String firstLocation;
        private final String firstVersion;
        private final String secondLocation;
        private final String secondVersion;

        public PluginConflictException(String pluginId,
                                       String firstLocation,
                                       String firstVersion,
                                       String secondLocation,
                                       String secondVersion,
                                       String message) {
            super(message);
            this.pluginId = pluginId;
            this.firstLocation = firstLocation;
            this.firstVersion = firstVersion;
            this.secondLocation = secondLocation;
            this.secondVersion = secondVersion;
        }

        public String pluginId() {
            return pluginId;
        }

        public String getPluginId() {
            return pluginId;
        }

        public String firstLocation() {
            return firstLocation;
        }

        public String secondLocation() {
            return secondLocation;
        }

        public String firstVersion() {
            return firstVersion;
        }

        public String secondVersion() {
            return secondVersion;
        }

        public List<String> conflictLocations() {
            return List.of(firstLocation == null ? "" : firstLocation,
                    secondLocation == null ? "" : secondLocation);
        }
    }
}
