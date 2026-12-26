package com.packmix;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class PackMixScreen extends Screen {
	private static final int CELL = 30;
	private static final int SIDE = 100;
	private static final int RIGHT = 90;
	private static final String[] BOTTOM = {"Применить", "Убрать всё", "Папка", "Обновить", "Тема", "Цвет"};

	private final State state = new State();
	private final Map<String, Icon> icons = new HashMap<>();
	private final Map<String, String> paths = new HashMap<>();
	private PackMixer.Category category = PackMixer.Category.SWORD;
	private List<String> packs = List.of();
	private boolean onlyFavorites;
	private int scroll;
	private String status = "ЛКМ выбрать, ПКМ в избранное. Паки .zip перетащи сюда";
	private String query = "";

	private int x0, y0, w, h, columns, rows;

	public PackMixScreen() {
		super(Component.literal("PackMix"));
	}

	@Override
	protected void init() {
		w = Math.min(width - 8, 460);
		h = Math.min(height - 8, 250);
		x0 = (width - w) / 2;
		y0 = (height - h) / 2;
		columns = Math.max(1, (w - SIDE - RIGHT - 8) / CELL);
		rows = Math.max(1, (h - 66) / CELL);
		packs = PackMixer.listPacks(State.packsDir());

		EditBox search = new EditBox(font, x0 + SIDE + 4, y0 + 4, columns * CELL - 76, 16, Component.literal("Поиск"));
		search.setValue(query);
		search.setResponder(value -> {
			query = value;
			scroll = 0;
		});
		addRenderableWidget(search);
	}

	private Icon icon(String pack) {
		String key = category.name() + "/" + pack;
		if (!icons.containsKey(key)) {
			var preview = PackMixer.preview(State.packsDir(), pack, category);
			icons.put(key, preview == null ? null : Icon.read(preview.png(), 32));
			if (preview != null) paths.put(key, preview.path());
		}
		return icons.get(key);
	}

	/** Пустая строка означает обычную текстуру. */
	private List<String> entries() {
		List<String> result = new ArrayList<>();
		List<String> favorites = state.favorites(category);
		if (!onlyFavorites && query.isEmpty()) {
			result.add("");
			if (category == PackMixer.Category.FIRE) result.add(PackMixer.LOW_FIRE);
		}
		for (String pack : packs) {
			if (!pack.toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT))) continue;
			if (onlyFavorites && !favorites.contains(pack)) continue;
			if (icon(pack) != null) result.add(pack);
		}
		return result;
	}

	private String name(String pack) {
		if (pack.isEmpty()) return "Обычный";
		return pack.equals(PackMixer.LOW_FIRE) ? "Низкий огонь" : pack;
	}

	private int rowHeight() {
		return Math.max(9, (h - 22) / PackMixer.Category.values().length);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		boolean light = state.light();
		int bg = light ? 0xF0E8EAF0 : 0xF0151A24;
		int cell = light ? 0xFFC9CEDB : 0xFF252D3D;
		int text = light ? 0xFF151A24 : 0xFFE8EAF0;
		int accent = state.accent();

		g.fill(x0, y0, x0 + w, y0 + h, bg);
		g.text(font, "PackMix", x0 + 6, y0 + 8, accent, false);

		int y = y0 + 22;
		for (PackMixer.Category c : PackMixer.Category.values()) {
			if (c == category) g.fill(x0 + 2, y, x0 + SIDE - 2, y + rowHeight(), accent);
			g.text(font, c.title, x0 + 6, y + (rowHeight() - 8) / 2, c == category ? 0xFF000000 : text, false);
			y += rowHeight();
		}

		int gridX = x0 + SIDE + 4;
		int gridY = y0 + 24;
		Ui.button(g, font, onlyFavorites ? "Избранное" : "Все паки", gridX + columns * CELL - 72, y0 + 4, 70, 16, cell, text);

		List<String> list = entries();
		int maxScroll = Math.max(0, (list.size() + columns - 1) / columns - rows);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		List<String> favorites = state.favorites(category);
		String hovered = null;
		for (int i = scroll * columns; i < list.size() && i < (scroll + rows) * columns; i++) {
			String pack = list.get(i);
			int cx = gridX + (i % columns) * CELL;
			int cy = gridY + (i / columns - scroll) * CELL;
			g.fill(cx, cy, cx + CELL - 2, cy + CELL - 2, cell);
			if (pack.equals(PackMixer.LOW_FIRE)) {
				g.fill(cx + 6, cy + 18, cx + 22, cy + 22, 0xFFFF9A1F);
			} else if (pack.isEmpty()) {
				g.text(font, "—", cx + 11, cy + 10, text, false);
			} else {
				icon(pack).draw(g, cx + 2, cy + 2, 24);
			}
			if (favorites.contains(pack)) g.fill(cx + 22, cy + 2, cx + 26, cy + 6, 0xFFFFD83D);
			if (pack.equals(state.chosen(category))) Ui.frame(g, cx, cy, CELL - 2, CELL - 2, accent);
			if (Ui.inside(mouseX, mouseY, cx, cy, CELL - 2, CELL - 2)) hovered = pack;
		}

		// правая панель: крупное превью
		String shown = hovered != null ? hovered : state.chosen(category);
		int px = x0 + w - RIGHT;
		g.fill(px, y0 + 24, px + 84, y0 + 108, cell);
		if (!shown.isEmpty() && !shown.equals(PackMixer.LOW_FIRE) && icon(shown) != null) {
			icon(shown).draw(g, px + 10, y0 + 34, 64);
		}
		g.text(font, font.plainSubstrByWidth(name(shown), 84), px, y0 + 112, text, false);
		Ui.button(g, font, "Редактор", px, y0 + 126, 84, 16, cell, text);

		int bw = (w - 8) / BOTTOM.length;
		for (int i = 0; i < BOTTOM.length; i++) {
			Ui.button(g, font, BOTTOM[i], x0 + 4 + i * bw, y0 + h - 30, bw - 2, 16, i == 0 ? accent : cell, i == 0 ? 0xFF000000 : text);
		}
		g.text(font, font.plainSubstrByWidth(status, w - 8), x0 + 4, y0 + h - 11, text, false);

		super.extractRenderState(g, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();

		int y = y0 + 22;
		for (PackMixer.Category c : PackMixer.Category.values()) {
			if (Ui.inside(mx, my, x0, y, SIDE, rowHeight())) {
				category = c;
				scroll = 0;
				return true;
			}
			y += rowHeight();
		}

		int gridX = x0 + SIDE + 4;
		int gridY = y0 + 24;
		if (Ui.inside(mx, my, gridX + columns * CELL - 72, y0 + 4, 70, 16)) {
			onlyFavorites = !onlyFavorites;
			scroll = 0;
			return true;
		}
		if (Ui.inside(mx, my, gridX, gridY, columns * CELL, rows * CELL)) {
			int i = (scroll + (int) (my - gridY) / CELL) * columns + (int) (mx - gridX) / CELL;
			List<String> list = entries();
			if (i < list.size()) {
				String pack = list.get(i);
				if (event.button() == 0) {
					state.data.put(category.name(), pack);
					state.save();
					status = "Выбрано. Нажми «Применить»";
				} else if (!pack.isEmpty() && !pack.equals(PackMixer.LOW_FIRE)) {
					state.toggleFavorite(category, pack);
				}
			}
			return true;
		}
		if (Ui.inside(mx, my, x0 + w - RIGHT, y0 + 126, 84, 16)) {
			openEditor();
			return true;
		}
		int bw = (w - 8) / BOTTOM.length;
		for (int i = 0; i < BOTTOM.length; i++) {
			if (Ui.inside(mx, my, x0 + 4 + i * bw, y0 + h - 30, bw - 2, 16)) {
				bottom(i);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void bottom(int index) {
		switch (index) {
			case 0 -> status = state.apply();
			case 1 -> {
				for (PackMixer.Category c : PackMixer.Category.values()) state.data.remove(c.name());
				status = state.apply();
			}
			case 2 -> openFolder();
			case 3 -> {
				icons.clear();
				rebuildWidgets();
			}
			case 4 -> state.data.put("light", String.valueOf(!state.light()));
			default -> {
				int next = 0;
				for (int i = 0; i < State.ACCENTS.length; i++) {
					if (State.ACCENTS[i] == state.accent()) next = (i + 1) % State.ACCENTS.length;
				}
				state.data.put("accent", String.valueOf(next));
			}
		}
		state.save();
	}

	private void openFolder() {
		try {
			new ProcessBuilder("explorer.exe", State.packsDir().toAbsolutePath().toString()).start();
		} catch (IOException e) {
			status = "Ошибка: " + e.getMessage();
		}
	}

	private void openEditor() {
		String pack = state.chosen(category);
		if (pack.isEmpty() || pack.equals(PackMixer.LOW_FIRE) || icon(pack) == null) {
			status = "Сначала выбери пак, текстуру из которого править";
			return;
		}
		var preview = PackMixer.preview(State.packsDir(), pack, category);
		Icon source = preview == null ? null : Icon.read(preview.png(), 64);
		if (source != null) {
			minecraft.gui.setScreen(new EditorScreen(this, category, preview.path(), source));
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		scroll -= (int) Math.signum(vertical);
		return true;
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		int added = 0;
		try {
			for (Path file : files) {
				if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip")) continue;
				Files.copy(file, State.packsDir().resolve(file.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
				added++;
			}
			status = "Добавлено паков: " + added;
		} catch (IOException e) {
			status = "Ошибка: " + e.getMessage();
		}
		icons.clear();
		rebuildWidgets();
	}
}
