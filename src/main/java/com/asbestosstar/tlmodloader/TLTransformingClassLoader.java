package com.asbestosstar.tlmodloader;

import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSource;

import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/** Keeps launcher and mod types in a single class space when given a separate launcher classpath. */
final class TLTransformingClassLoader extends URLClassLoader {
	private final boolean splitClasspath;

	TLTransformingClassLoader(URL[] classpath, ClassLoader parent, boolean splitClasspath) {
		super(classpath, parent);
		this.splitClasspath = splitClasspath;
	}

	private static boolean isShared(String name) {
		return name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
				|| name.startsWith("com.asbestosstar.tlmodloader.") || name.startsWith("org.spongepowered.")
				|| name.startsWith("org.objectweb.asm.") || name.startsWith("net.fabricmc.accesswidener.")
				|| name.startsWith("com.llamalad7.mixinextras.");
	}

	@Override
	protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
		if (isShared(name) || (!splitClasspath && !name.startsWith("org.tlauncher.tlauncher."))) {
			return super.loadClass(name, resolve);
		}
		synchronized (getClassLoadingLock(name)) {
			Class<?> type = findLoadedClass(name);
			if (type == null) {
				String resource = name.replace('.', '/') + ".class";
				URL source = splitClasspath ? findResource(resource) : getParent().getResource(resource);
				if (source == null) {
					return super.loadClass(name, resolve);
				}
				try {
					var connection = source.openConnection();
					connection.setUseCaches(false);
					try (InputStream stream = connection.getInputStream()) {
						byte[] bytes = stream.readAllBytes();
						CodeSource codeSource = connection instanceof JarURLConnection jar
								? new CodeSource(jar.getJarFileURL(), jar.getCertificates())
								: new CodeSource(new URL(source, "../".repeat((int) resource.chars().filter(c -> c == '/').count()) + "./"), (java.security.cert.Certificate[]) null);
						IMixinTransformer transformer = TLMixinService.getTransformer();
						if (transformer != null) {
							bytes = transformer.transformClassBytes(name, name, bytes);
						}
						type = defineClass(name, bytes, 0, bytes.length, codeSource);
					}
				} catch (IOException e) {
					throw new ClassNotFoundException(name, e);
				}
			}
			if (resolve) {
				resolveClass(type);
			}
			return type;
		}
	}

	URL classResource(String name, String path) {
		String binaryName = name.replace('/', '.');
		if (splitClasspath && !isShared(binaryName)) {
			URL resource = findResource(path);
			if (resource != null) {
				return resource;
			}
		}
		return super.getResource(path);
	}

	boolean isDefined(String name) {
		return findLoadedClass(name.replace('/', '.')) != null;
	}
}
