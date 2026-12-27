package com.asbestosstar.tlmodloader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.jar.JarFile;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Exports transformed launcher classes without invoking launcher or mod entrypoints. */
public final class TLTransformExport {
	private TLTransformExport() { }

	public static void main(String[] args) throws Exception {
		if (args.length != 2) throw new IllegalArgumentException("Expected input and output JAR paths");
		var output = Path.of(args[1]).toAbsolutePath();
		Files.createDirectories(output.getParent());
		var temp = Files.createTempFile(output.getParent(), "transform-", ".jar");
		try {
			TLLaunchWrapper.prepare();
			var transformer = TLMixinService.getTransformer();
			if (transformer == null) throw new IllegalStateException("Mixin transformer unavailable");
			try (var jar = new JarFile(args[0]); var zip = new ZipOutputStream(Files.newOutputStream(temp))) {
				var entries = jar.entries();
				while (entries.hasMoreElements()) {
					var entry = entries.nextElement();
					var path = entry.getName();
					if (!path.endsWith(".class") || path.startsWith("META-INF/") || path.equals("module-info.class")) continue;
					var name = path.substring(0, path.length() - 6).replace('/', '.');
					try (var input = jar.getInputStream(entry)) {
						zip.putNextEntry(new ZipEntry(path));
						zip.write(transformer.transformClassBytes(name, name, input.readAllBytes()));
						zip.closeEntry();
					}
				}
			}
			Files.move(temp, output, StandardCopyOption.REPLACE_EXISTING);
		} finally {
			Files.deleteIfExists(temp);
		}
	}
}
