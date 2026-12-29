package com.jxrisk.app.datamid.plugin;

import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;

/**
 * Child-first class loader for external plugin JARs.
 * Parent-first whitelist: {@code java.*}, {@code javax.*}, {@code jakarta.*},
 * {@code com.jxdatamid.spi.*} and {@code org.slf4j.*}. Everything else is loaded child-first.
 */
public class PluginIsolatedClassLoader extends URLClassLoader {

    private static final String[] PARENT_FIRST_PREFIXES = {
            "java.",
            "javax.",
            "jakarta.",
            "com.jxdatamid.spi.",
            "org.slf4j."
    };

    public PluginIsolatedClassLoader(URL[] urls, ClassLoader parent) {
        super(urls, parent);
    }

    public PluginIsolatedClassLoader(Path jarPath, ClassLoader parent) {
        this(toUrls(jarPath), parent);
    }

    private static URL[] toUrls(Path jarPath) {
        if (jarPath == null) {
            throw new IllegalArgumentException("jarPath must not be null");
        }
        try {
            return new URL[]{jarPath.toUri().toURL()};
        } catch (MalformedURLException ex) {
            throw new IllegalArgumentException("Invalid plugin jar path: " + jarPath, ex);
        }
    }

    public static boolean isParentFirst(String className) {
        if (className == null) {
            return false;
        }
        for (String prefix : PARENT_FIRST_PREFIXES) {
            if (className.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        synchronized (getClassLoadingLock(name)) {
            Class<?> loaded = findLoadedClass(name);
            if (loaded == null) {
                if (isParentFirst(name)) {
                    loaded = loadFromParent(name);
                    if (loaded == null) {
                        loaded = findClass(name);
                    }
                } else {
                    try {
                        loaded = findClass(name);
                    } catch (ClassNotFoundException ex) {
                        loaded = loadFromParent(name);
                        if (loaded == null) {
                            throw ex;
                        }
                    }
                }
            }
            if (resolve) {
                resolveClass(loaded);
            }
            return loaded;
        }
    }

    private Class<?> loadFromParent(String name) throws ClassNotFoundException {
        ClassLoader parent = getParent();
        if (parent != null) {
            return parent.loadClass(name);
        }
        return findSystemClass(name);
    }
}
