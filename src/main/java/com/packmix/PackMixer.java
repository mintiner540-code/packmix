package com.packmix;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Собирает из выбранных паков один смешанный пак. Не зависит от классов Minecraft. */
public final class PackMixer {
	public static final String OUTPUT = "PackMix_generated";
	private static final String TEXTURES = "assets/minecraft/textures/";

	public enum Category {
		SWORD("Меч", "item/[a-z]+_sword"),
		ARMOR("Броня", "item/[a-z]+_(helmet|chestplate|leggings|boots)|entity/equipment/humanoid(_leggings)?/[a-z_]+"),
		PEARL("Перки", "item/ender_pearl"),
		GAPPLE("Гэплы", "item/(enchanted_)?golden_apple"),
		CRYSTAL("Кристаллы", "item/end_crystal|entity/end_crystal/[a-z_]+"),
		TOTEM("Тотем", "item/totem_of_undying"),
		BOW("Лук и арбалет", "item/(bow|crossbow)(_[a-z0-9_]+)?");

		public final String title;
		private final Pattern pattern;

		Category(String title, String regex) {
			this.title = title;
			this.pattern = Pattern.compile("(" + regex + ")\\.png");
		}
	}

	/** Переводит пути старых паков (1.8 и т.п.) в современные. */
	static String modernPath(String p) {
		if (p.startsWith("items/")) {
			String n = p.substring(6)
					.replace("apple_golden", "golden_apple")
					.replace("wood_sword", "wooden_sword")
					.replace("gold_", "golden_")
					.replace("bow_standby", "bow")
					.replace("totem.", "totem_of_undying.");
			return "item/" + n;
		}
		if (p.startsWith("models/armor/")) {
			var m = Pattern.compile("models/armor/([a-z]+)_layer_([12])(\\.png.*)").matcher(p);
			if (m.matches()) {
				String material = m.group(1);
				String folder = m.group(2).equals("1") ? "humanoid" : "humanoid_leggings";
				return "entity/equipment/" + folder + "/" + material + m.group(3);
			}
		}
		return p;
	}

	public static List<String> listPacks(Path dir) {
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(p -> !p.getFileName().toString().equals(OUTPUT))
					.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".zip") || Files.isRegularFile(p.resolve("pack.mcmeta")))
					.map(p -> p.getFileName().toString())
					.sorted(String.CASE_INSENSITIVE_ORDER)
					.toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	public static int build(Path packsDir, Map<String, String> choice) throws IOException {
		Path out = packsDir.resolve(OUTPUT);
		delete(out);
		Files.createDirectories(out);
		Files.writeString(out.resolve("pack.mcmeta"),
				"{\"pack\":{\"description\":\"PackMix\",\"min_format\":104,\"max_format\":104}}");

		int count = 0;
		for (Category c : Category.values()) {
			String name = choice.getOrDefault(c.name(), "");
			if (name.isEmpty()) continue;
			Path pack = packsDir.resolve(name);
			if (Files.isDirectory(pack)) {
				count += copy(pack, out, c);
			} else if (Files.isRegularFile(pack)) {
				try (FileSystem zip = FileSystems.newFileSystem(pack)) {
					count += copy(zip.getPath("/"), out, c);
				}
			}
		}
		return count;
	}

	private static int copy(Path root, Path out, Category category) throws IOException {
		Path textures = root.resolve(TEXTURES);
		if (!Files.isDirectory(textures)) return 0;
		List<Path> files;
		try (Stream<Path> s = Files.walk(textures)) {
			// старые пути идут первыми, чтобы современные их перезаписали
			files = s.filter(Files::isRegularFile)
					.sorted(Comparator.comparing((Path p) -> {
						String r = textures.relativize(p).toString().replace('\\', '/');
						return modernPath(r).equals(r) ? 1 : 0;
					}))
					.toList();
		}
		int count = 0;
		for (Path file : files) {
			String path = modernPath(textures.relativize(file).toString().replace('\\', '/'));
			boolean meta = path.endsWith(".png.mcmeta");
			String png = meta ? path.substring(0, path.length() - ".mcmeta".length()) : path;
			if (!category.pattern.matcher(png).matches()) continue;
			Path target = out.resolve(TEXTURES + path);
			Files.createDirectories(target.getParent());
			Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
			if (!meta) count++;
		}
		return count;
	}

	private static void delete(Path dir) throws IOException {
		if (!Files.exists(dir)) return;
		try (Stream<Path> s = Files.walk(dir)) {
			for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
		}
	}

	public static Map<String, String> load(Path file) {
		Map<String, String> result = new LinkedHashMap<>();
		Properties props = new Properties();
		try (Reader r = Files.newBufferedReader(file)) {
			props.load(r);
		} catch (IOException ignored) {
			// первый запуск: файла ещё нет
		}
		props.stringPropertyNames().forEach(k -> result.put(k, props.getProperty(k)));
		return result;
	}

	public static void save(Path file, Map<String, String> choice) throws IOException {
		Properties props = new Properties();
		props.putAll(choice);
		Files.createDirectories(file.getParent());
		try (Writer w = Files.newBufferedWriter(file)) {
			props.store(w, "PackMix");
		}
	}
}
