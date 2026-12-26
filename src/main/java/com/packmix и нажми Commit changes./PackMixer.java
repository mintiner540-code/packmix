package com.packmix;

import java.awt.image.BufferedImage;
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

import javax.imageio.ImageIO;

/** Собирает из выбранных паков один смешанный пак. Не зависит от классов Minecraft. */
public final class PackMixer {
	public static final String OUTPUT = "PackMix_generated";
	private static final String TEXTURES = "assets/minecraft/textures/";

	/** Встроенный вариант для категории "Огонь". */
	public static final String LOW_FIRE = "*low_fire";

	public enum Category {
		SWORD("Мечи", "item/[a-z]+_sword", "item/netherite_sword", "item/diamond_sword"),
		AXE("Топоры", "item/[a-z]+_axe", "item/diamond_axe", "item/netherite_axe"),
		MACE("Булава", "item/mace", "item/mace"),
		WIND("Заряд ветра", "item/wind_charge", "item/wind_charge"),
		COBWEB("Паутина", "block/cobweb", "block/cobweb"),
		CROSSHAIR("Прицелы", "gui/sprites/hud/crosshair", "gui/sprites/hud/crosshair"),
		DIAMOND_ARMOR("Алмазная броня", "item/diamond_(helmet|chestplate|leggings|boots)|entity/equipment/humanoid(_leggings)?/diamond", "item/diamond_chestplate", "item/diamond_helmet"),
		NETHERITE_ARMOR("Незер броня", "item/netherite_(helmet|chestplate|leggings|boots)|entity/equipment/humanoid(_leggings)?/netherite", "item/netherite_chestplate", "item/netherite_helmet"),
		SHIELD("Щиты", "entity/shield(_base[a-z_]*|/[a-z_]+)|item/shield(_blocking)?", "entity/shield_base_nopattern", "entity/shield/shield_base_nopattern", "entity/shield_base"),
		HEARTS("Здоровье и еда", "gui/sprites/hud/(heart/[a-z_]+|food_[a-z_]+)", "gui/sprites/hud/heart/full", "gui/sprites/hud/food_full"),
		PEARL("Перки", "item/ender_pearl", "item/ender_pearl"),
		GAPPLE("Гэплы", "item/(enchanted_)?golden_apple", "item/golden_apple"),
		CRYSTAL("Кристаллы", "item/end_crystal|entity/end_crystal/[a-z_]+", "item/end_crystal"),
		TOTEM("Тотем", "item/totem_of_undying", "item/totem_of_undying"),
		BOW("Лук и арбалет", "item/(bow|crossbow)(_[a-z0-9_]+)?", "item/bow", "item/crossbow_standby"),
		FIRE("Огонь", "block/fire_[01]", "block/fire_1", "block/fire_0");

		public final String title;
		private final Pattern pattern;
		public final List<String> previews;

		Category(String title, String regex, String... previews) {
			this.title = title;
			this.pattern = Pattern.compile("(" + regex + ")\\.png");
			this.previews = List.of(previews);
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
		if (p.startsWith("blocks/")) {
			return "block/" + p.substring(7).replace("web.", "cobweb.").replace("fire_layer_", "fire_");
		}
		return p;
	}

	/** Путь картинки превью и её байты, или null, если в паке нет ничего из этой категории. */
	public record Preview(String path, byte[] png) { }

	public static Preview preview(Path packsDir, String pack, Category c) {
		Path file = packsDir.resolve(pack);
		try {
			if (Files.isDirectory(file)) return preview(file, c);
			try (FileSystem zip = FileSystems.newFileSystem(file)) {
				return preview(zip.getPath("/"), c);
			}
		} catch (Exception e) {
			return null; // повреждённый пак просто не показываем
		}
	}

	private static Preview preview(Path root, Category c) throws IOException {
		Path textures = root.resolve(TEXTURES);
		if (!Files.isDirectory(textures)) return null;
		Map<String, Path> found = new LinkedHashMap<>();
		try (Stream<Path> s = Files.walk(textures)) {
			for (Path f : s.filter(Files::isRegularFile).toList()) {
				String raw = textures.relativize(f).toString().replace('\\', '/');
				String modern = modernPath(raw);
				if (!modern.endsWith(".png") || !c.pattern.matcher(modern).matches()) continue;
				if (raw.equals(modern)) found.put(modern, f);
				else found.putIfAbsent(modern, f);
			}
		}
		if (found.isEmpty()) return null;
		String key = found.keySet().stream().sorted().findFirst().get();
		for (String wanted : c.previews) {
			if (found.containsKey(wanted + ".png")) {
				key = wanted + ".png";
				break;
			}
		}
		return new Preview(key, Files.readAllBytes(found.get(key)));
	}

	/** Сохраняет одну картинку как новый пак и возвращает его имя. */
	public static String savePack(Path packsDir, String texturePath, byte[] png) throws IOException {
		int n = 1;
		while (Files.exists(packsDir.resolve("MyEdit_" + n))) n++;
		Path out = packsDir.resolve("MyEdit_" + n);
		Path target = out.resolve(TEXTURES + texturePath);
		Files.createDirectories(target.getParent());
		Files.write(target, png);
		writeMeta(out, "Моя текстура");
		return "MyEdit_" + n;
	}

	private static void writeMeta(Path dir, String description) throws IOException {
		Files.writeString(dir.resolve("pack.mcmeta"),
				"{\"pack\":{\"description\":\"" + description + "\",\"min_format\":97,\"max_format\":104}}");
	}

	/** Низкий огонь: пламя только в нижней четверти, остальное прозрачное. */
	private static int lowFire(Path out) throws IOException {
		var image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		int[] heights = {2, 3, 4, 2, 3, 2, 4, 3, 2, 3, 4, 2, 3, 4, 2, 3};
		for (int x = 0; x < 16; x++) {
			for (int i = 0; i < heights[x]; i++) {
				image.setRGB(x, 15 - i, i == 0 ? 0xFFFFE066 : i < 3 ? 0xFFFF9A1F : 0xFFE0491A);
			}
		}
		Path dir = out.resolve(TEXTURES + "block");
		Files.createDirectories(dir);
		ImageIO.write(image, "png", dir.resolve("fire_0.png").toFile());
		ImageIO.write(image, "png", dir.resolve("fire_1.png").toFile());
		return 2;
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
		writeMeta(out, "PackMix");

		int count = 0;
		for (Category c : Category.values()) {
			String name = choice.getOrDefault(c.name(), "");
			if (name.isEmpty()) continue;
			if (name.equals(LOW_FIRE)) {
				count += lowFire(out);
				continue;
			}
			Path pack = packsDir.resolve(name);
			if (Files.isDirectory(pack)) {
				count += copyAll(pack, out, c);
			} else if (Files.isRegularFile(pack)) {
				try (FileSystem zip = FileSystems.newFileSystem(pack)) {
					count += copyAll(zip.getPath("/"), out, c);
				}
			}
		}
		return count;
	}

	/** Корень пака и его overlay-папки: картинки, затем модели. */
	private static int copyAll(Path pack, Path out, Category c) throws IOException {
		List<Path> roots = new ArrayList<>();
		roots.add(pack);
		try (Stream<Path> s = Files.list(pack)) {
			s.filter(p -> Files.isDirectory(p.resolve("assets"))).sorted().forEach(roots::add);
		}
		int count = 0;
		for (Path root : roots) {
			count += copy(root, out, c);
			count += copyModels(root, out, c);
		}
		return count;
	}

	private static final Pattern JSON_STRING = Pattern.compile("\"((?:[a-z0-9_.-]+:)?[a-z0-9_./-]+)\"");

	/** Копирует модели предметов и брони вместе со всем, на что они ссылаются. */
	private static int copyModels(Path root, Path out, Category c) throws IOException {
		Path minecraft = root.resolve("assets/minecraft");
		if (!Files.isDirectory(minecraft)) return 0;
		List<Path> queue = new ArrayList<>();
		for (String folder : new String[] {"items", "models/item", "equipment"}) {
			Path dir = minecraft.resolve(folder);
			if (!Files.isDirectory(dir)) continue;
			try (Stream<Path> s = Files.list(dir)) {
				for (Path file : s.filter(Files::isRegularFile).toList()) {
					String name = file.getFileName().toString();
					if (!name.endsWith(".json")) continue;
					name = name.substring(0, name.length() - 5);
					boolean wanted = folder.equals("equipment")
							? (c == Category.DIAMOND_ARMOR && name.equals("diamond")) || (c == Category.NETHERITE_ARMOR && name.equals("netherite"))
							: c.pattern.matcher("item/" + name + ".png").matches();
					if (wanted) queue.add(file);
				}
			}
		}
		int count = 0;
		var seen = new java.util.HashSet<String>();
		for (int i = 0; i < queue.size(); i++) {
			Path file = queue.get(i);
			if (!seen.add(root.relativize(file).toString())) continue;
			String json = Files.readString(file);
			// модели старых паков (1.8) новую игру только ломают
			if (json.contains("\"items/") || json.contains("\"blocks/")) continue;
			count += copyFile(root, out, file);
			var m = JSON_STRING.matcher(json);
			while (m.find()) {
				String value = m.group(1);
				int colon = value.indexOf(':');
				Path assets = root.resolve("assets").resolve(colon < 0 ? "minecraft" : value.substring(0, colon));
				String path = value.substring(colon + 1);
				if (path.isEmpty() || path.startsWith("/") || path.contains("..")) continue;
				Path model = assets.resolve("models/" + path + ".json");
				if (Files.isRegularFile(model)) queue.add(model);
				for (String folder : new String[] {"textures/", "textures/entity/equipment/humanoid/", "textures/entity/equipment/humanoid_leggings/"}) {
					Path texture = assets.resolve(folder + path + ".png");
					if (!Files.isRegularFile(texture)) continue;
					count += copyFile(root, out, texture);
					Path meta = assets.resolve(folder + path + ".png.mcmeta");
					if (Files.isRegularFile(meta)) copyFile(root, out, meta);
				}
			}
		}
		return count;
	}

	private static int copyFile(Path root, Path out, Path file) throws IOException {
		Path target = out.resolve(root.relativize(file).toString().replace('\\', '/'));
		Files.createDirectories(target.getParent());
		Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
		return 1;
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
