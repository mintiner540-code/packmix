package com.packmix;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class PackMixScreen extends Screen {
	private static final String PACK_ID = "file/" + PackMixer.OUTPUT;
	private Map<String, String> choice;
	private List<String> packs;
	private String status = "Перетащи .zip пак в это окно, чтобы добавить";

	public PackMixScreen() {
		super(Component.literal("PackMix"));
	}

	private Path packsDir() {
		return minecraft.getResourcePackDirectory();
	}

	private Path configFile() {
		return minecraft.gameDirectory.toPath().resolve("config").resolve("packmix.properties");
	}

	@Override
	protected void init() {
		if (choice == null) choice = PackMixer.load(configFile());
		packs = PackMixer.listPacks(packsDir());

		int left = width / 2 - 150;
		int y = 8;
		addRenderableWidget(new StringWidget(left, y, 300, 12, Component.literal(status), font));
		y += 16;

		for (PackMixer.Category c : PackMixer.Category.values()) {
			String current = choice.getOrDefault(c.name(), "");
			String label = c.title + ": " + (current.isEmpty() ? "обычный" : current);
			addRenderableWidget(Button.builder(Component.literal("<"), b -> cycle(c, -1)).bounds(left, y, 20, 20).build());
			addRenderableWidget(Button.builder(Component.literal(label), b -> cycle(c, 1)).bounds(left + 22, y, 256, 20).build());
			addRenderableWidget(Button.builder(Component.literal(">"), b -> cycle(c, 1)).bounds(left + 280, y, 20, 20).build());
			y += 22;
		}

		y += 4;
		addRenderableWidget(Button.builder(Component.literal("Применить"), b -> apply()).bounds(left, y, 98, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Папка паков"), b -> { try { new ProcessBuilder("explorer.exe", packsDir().toAbsolutePath().toString()).start(); } catch (IOException e) { status = "Ошибка: " + e.getMessage(); rebuildWidgets(); } }).bounds(left + 101, y, 98, 20).build());
		addRenderableWidget(Button.builder(Component.literal("Обновить"), b -> rebuildWidgets()).bounds(left + 202, y, 98, 20).build());
	}

	private void cycle(PackMixer.Category c, int step) {
		// позиция 0 = обычные текстуры, дальше паки по порядку
		int index = packs.indexOf(choice.getOrDefault(c.name(), "")) + 1;
		index = Math.floorMod(index + step, packs.size() + 1);
		choice.put(c.name(), index == 0 ? "" : packs.get(index - 1));
		rebuildWidgets();
	}

	private void apply() {
		try {
			int count = PackMixer.build(packsDir(), choice);
			PackMixer.save(configFile(), choice);

			var repository = minecraft.getResourcePackRepository();
			repository.reload();
			repository.removePack(PACK_ID);
			repository.addPack(PACK_ID);
			minecraft.options.resourcePacks.remove(PACK_ID);
			minecraft.options.resourcePacks.add(PACK_ID);
			minecraft.options.save();
			minecraft.reloadResourcePacks();
			status = "Готово, заменено файлов: " + count;
		} catch (IOException e) {
			status = "Ошибка: " + e.getMessage();
		}
		rebuildWidgets();
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		int added = 0;
		try {
			for (Path file : files) {
				if (!file.getFileName().toString().toLowerCase().endsWith(".zip")) continue;
				Files.copy(file, packsDir().resolve(file.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
				added++;
			}
			status = "Добавлено паков: " + added;
		} catch (IOException e) {
			status = "Ошибка: " + e.getMessage();
		}
		rebuildWidgets();
	}
}
