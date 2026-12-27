package com.asbestosstar.tlmodloader;

import com.asbestosstar.tlmodloader.discovery.ModDiscoverer;
import com.asbestosstar.tlmodloader.mod.ModContainer;
import org.spongepowered.asm.mixin.Mixins;

import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class TLLaunchWrapper {
	private static final String TL_MAIN_CLASS = "org.tlauncher.tlauncher.rmo.TLauncher";
	private static final File MODS_DIR = new File("mods").getAbsoluteFile();

	/** Returns the directory used to discover TLauncher mods for this launch. */
	public static Path getModsDirectory() {
		return MODS_DIR.toPath();
	}
	private static final File CACHE_DIR = new File(".tlmodcache");

	public static void main(String[] args) throws Exception {
		var mods = prepare();
		// 6. Trigger Mod Entrypoints
		for (ModContainer mod : mods) {
			for (String entrypoint : mod.getEntrypoints()) {
				System.out.println("[TLModLoader] Invoking mod entrypoint: " + entrypoint);
				Class<?> clazz = Class.forName(entrypoint, false, targetClassLoader);
				Method initMethod = clazz.getDeclaredMethod("init");
				initMethod.invoke(null);
			}
		}

		System.out.println("[TLModLoader] Handing control over to TLauncher...");

		// 7. Launch actual TLauncher using the transforming class loader
		String mainClass = System.getProperty("tlmodloader.launcherMainClass", TL_MAIN_CLASS);
		Class<?> tlauncherClass = Class.forName(mainClass, true, targetClassLoader);
		Method mainMethod = tlauncherClass.getMethod("main", String[].class);
		mainMethod.invoke(null, (Object) args);
	}

	static List<ModContainer> prepare() throws Exception {
		System.out.println("[TLModLoader] Initialising TLauncher Mod Loader...");

		CACHE_DIR.mkdirs();
		if (!MODS_DIR.exists()) {
			MODS_DIR.mkdirs();
		}

		// 1. Discover mods
		List<ModContainer> mods = ModDiscoverer.discoverMods(MODS_DIR);

		// Define launcher classes through the loader that applies the transforms.
		String launcherClasspath = System.getProperty("tlmodloader.launcherClasspath");
		List<URL> modUrls = new ArrayList<>();
		addClasspath(modUrls, "tlmodloader.launcherClasspath");
		for (ModContainer mod : mods) {
			modUrls.addAll(mod.getAllClasspathUrls());
		}
		addClasspath(modUrls, "tlmodloader.libraryClasspath");
		targetClassLoader = new TLTransformingClassLoader(modUrls.toArray(URL[]::new),
				TLLaunchWrapper.class.getClassLoader(), launcherClasspath != null);
		Thread.currentThread().setContextClassLoader(targetClassLoader);

		// 3. Prepare Access Wideners and Coremods
		for (ModContainer mod : mods) {
			TLMixinBootstrap.applyAccessWideners(mod.getAccessWideners());
			for (String coremod : mod.getCoremods()) {
				TLMixinBootstrap.registerCoremod(coremod);
			}
		}

		// 4. Initialize Mixin environment
		System.out.println("[TLModLoader] Bootstrapping Mixin environment...");
		TLMixinBootstrap.init();

		// 5. Register Mixin Configs
		String frameClass = "org.tlauncher.tlauncher.ui.TLauncherFrame";
		if (targetClassLoader.classResource(frameClass, frameClass.replace('.', '/') + ".class") != null) {
			Mixins.addConfiguration("tlmodloader.menu.mixins.json");
		}
		for (ModContainer mod : mods) {
			for (String mixinConfig : mod.getMixins()) {
				System.out.println("[TLModLoader] Registering Mixin config: " + mixinConfig);
				Mixins.addConfiguration(mixinConfig);
			}
		}

		return mods;
	}

	private static void addClasspath(List<URL> urls, String property) throws Exception {
		String classpath = System.getProperty(property);
		if (classpath == null || classpath.isEmpty()) return;
		for (String entry : classpath.split(Pattern.quote(File.pathSeparator), -1)) {
			Path path = Path.of(entry).toAbsolutePath().normalize();
			if (entry.isBlank() || (!Files.isRegularFile(path) && !Files.isDirectory(path))) {
				throw new IllegalArgumentException("Invalid " + property + " entry: " + entry);
			}
			urls.add(path.toUri().toURL());
		}
	}

	private static TLTransformingClassLoader targetClassLoader;

	static TLTransformingClassLoader getTargetClassLoader() {
		return targetClassLoader;
	}
}
