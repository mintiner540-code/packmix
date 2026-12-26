package com.packmix;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;

/** Выбор, избранное и настройки; применение паков. */
final class State {
	private static final String PACK_ID = "file/" + PackMixer.OUTPUT;
	static final int[] ACCENTS = {0xFF3DA9F5, 0xFF45D68C, 0xFF9B7BFF, 0xFFFF7BA8};

	final Map<String, String> data;

	State() {
		data = PackMixer.load(file());
	}

	private static Path file() {
		return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("packmix.properties");
	}

	static Path packsDir() {
		return Minecraft.getInstance().getResourcePackDirectory();
	}

	String chosen(PackMixer.Category c) {
		return data.getOrDefault(c.name(), "");
	}

	List<String> favorites(PackMixer.Category c) {
		String value = data.getOrDefault("fav." + c.name(), "");
		return value.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(value.split("\\|")));
	}

	void toggleFavorite(PackMixer.Category c, String pack) {
		List<String> list = favorites(c);
		if (!list.remove(pack)) list.add(pack);
		data.put("fav." + c.name(), String.join("|", list));
		save();
	}

	boolean light() {
		return "true".equals(data.get("light"));
	}

	int accent() {
		try {
			return ACCENTS[Math.floorMod(Integer.parseInt(data.getOrDefault("accent", "0")), ACCENTS.length)];
		} catch (NumberFormatException e) {
			return ACCENTS[0];
		}
	}

	void save() {
		try {
			PackMixer.save(file(), data);
		} catch (IOException ignored) {
			// настройки не критичны
		}
	}

	String apply() {
		Minecraft mc = Minecraft.getInstance();
		try {
			int count = PackMixer.build(packsDir(), data);
			save();
			var repository = mc.getResourcePackRepository();
			repository.reload();
			repository.removePack(PACK_ID);
			repository.addPack(PACK_ID);
			mc.options.resourcePacks.remove(PACK_ID);
			mc.options.resourcePacks.add(PACK_ID);
			mc.options.save();
			mc.reloadResourcePacks();
			return "Готово, заменено файлов: " + count;
		} catch (IOException e) {
			return "Ошибка: " + e.getMessage();
		}
	}
}
