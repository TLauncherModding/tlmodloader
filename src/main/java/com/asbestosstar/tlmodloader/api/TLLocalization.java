package com.asbestosstar.tlmodloader.api;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Language-tag based translations shared by TLModLoader and its mods. */
public final class TLLocalization {
	private static final Map<String, Map<String, String>> TEXT = new ConcurrentHashMap<>();
	private static volatile String languageCode = "en";

	static {
		builtin("en", "File", "About TLauncher Modding",
				"TLModLoader loads mods for TLauncher itself, not Minecraft.\nMods can add launcher features, change behavior with Mixins, and expose launcher code with access wideners.",
				"Open TLModLoader Mods Folder", "Could not open the mods folder automatically. Open this path manually:");
		builtin("es", "Archivo", "Acerca de los mods de TLauncher",
				"TLModLoader carga mods para TLauncher, no para Minecraft.\nLos mods pueden añadir funciones, cambiar el comportamiento con Mixins y ampliar el acceso al código con Access Wideners.",
				"Abrir la carpeta de mods de TLModLoader", "No se pudo abrir la carpeta de mods automáticamente. Abre esta ruta manualmente:");
		builtin("ru", "Файл", "О модификациях TLauncher",
				"TLModLoader загружает моды для самого TLauncher, а не для Minecraft.\nМоды могут добавлять функции, менять поведение лаунчера с помощью Mixins и открывать доступ к его коду с помощью Access Wideners.",
				"Открыть папку модов TLModLoader", "Не удалось открыть папку модов автоматически. Откройте этот путь вручную:");
	}

	private TLLocalization() { }

	private static void builtin(String language, String file, String about, String description, String openMods, String openModsFailed) {
		TEXT.put(language, Map.of("tlmodloader:file", file, "tlmodloader:about", about,
				"tlmodloader:about.description", description, "tlmodloader:about.openMods", openMods,
				"tlmodloader:about.openModsFailed", openModsFailed));
	}

	/** Registers translations for a language tag such as {@code en} or {@code es-MX}. Use {@code modid:key} keys. */
	public static void registerTranslations(String language, Map<String, String> translations) {
		String tag = locale(language).toLanguageTag();
		var copy = Map.copyOf(translations);
		for (String key : copy.keySet()) {
			if (!key.matches("[^:]+:[^:]+") || key.startsWith("tlmodloader:")) {
				throw new IllegalArgumentException("Expected a mod-owned translation key: " + key);
			}
		}
		TEXT.compute(tag, (unused, previous) -> {
			var merged = new HashMap<>(previous == null ? Map.of() : previous);
			merged.putAll(copy);
			return Map.copyOf(merged);
		});
		TLMenu.refresh();
	}

	/** Current launcher language tag, or English before the launcher UI initializes. */
	public static String getLanguageCode() {
		return languageCode;
	}

	public static String translate(String key) {
		return translate(languageCode, key);
	}

	/** Resolves an exact language tag, base language, then English; returns the key if missing. */
	public static String translate(String language, String key) {
		Locale locale = locale(language);
		String value = TEXT.getOrDefault(locale.toLanguageTag(), Map.of()).get(key);
		if (value == null) value = TEXT.getOrDefault(locale.getLanguage(), Map.of()).get(key);
		return value != null ? value : TEXT.get("en").getOrDefault(key, key);
	}

	static void updateLauncherLocale(Locale locale) {
		languageCode = locale == null || locale.getLanguage().isEmpty() ? "en" : locale.toLanguageTag();
	}

	private static Locale locale(String language) {
		return new Locale.Builder().setLanguageTag(language.trim().replace('_', '-')).build();
	}
}
