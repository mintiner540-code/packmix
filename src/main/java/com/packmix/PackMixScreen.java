package com.packmix;

import java.io.IOException;

import com.mojang.blaze3d.platform.InputConstants;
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
	private static final int SIDE = 8;
	private static final int RIGHT = 90;
	private static final String[] BOTTOM = {"Применить", "Убрать всё", "Папка", "Обновить", "Тема"};
	private static final String[] COLUMNS = {"Оружие", "Броня", "PvP", "Вид"};
	private static final PackMixer.Category[][] GROUPS = {
		{PackMixer.Category.SWORD, PackMixer.Category.AXE, PackMixer.Category.MACE, PackMixer.Category.BOW, PackMixer.Category.SHIELD},
		{PackMixer.Category.DIAMOND_ARMOR, PackMixer.Category.NETHERITE_ARMOR, PackMixer.Category.TOTEM},
		{PackMixer.Category.PEARL, PackMixer.Category.GAPPLE, PackMixer.Category.CRYSTAL, PackMixer.Category.WIND, PackMixer.Category.COBWEB},
		{PackMixer.Category.CROSSHAIR, PackMixer.Category.HEARTS, PackMixer.Category.FIRE}};
	private static final int ROW = 20;
	private boolean picking;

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
		w = Math.min(width - 8, 380);
		h = Math.min(height - 8, 250);
		x0 = (width - w) / 2;
		y0 = (height - h) / 2;
		columns = Math.max(1, (w - SIDE - RIGHT - 8) / CELL);

		rows = Math.max(1, (h - 66) / CELL);
		packs = PackMixer.listPacks(State.packsDir());

		if (!picking) return;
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

	private int columnWidth() {
		return Math.min(112, (width - 8) / COLUMNS.length);
	}

	private int columnX(int i) {
		return (width - columnWidth() * COLUMNS.length) / 2 + i * columnWidth() + 3;
	}

	private int columnY() {
		return Math.max(22, (height - 170) / 2);
	}

	private int bottomX(int i) {
		return (width - BOTTOM.length * 64) / 2 + i * 64;
	}

	private int dotX(int i) {
		return (width - State.ACCENTS.length * 14) / 2 + i * 14;
	}

	private void drawMenu(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		boolean light = state.light();
		int panel = light ? 0xC8F2F3F8 : 0xB0101014;
		int row = light ? 0x90BCC2D4 : 0x80262630;
		int hover = light ? 0xC0A8B0C8 : 0xB03A3A48;
		int text = light ? 0xFF151A24 : 0xFFD8D8E0;
		int accent = state.accent();
		int cw = columnWidth() - 6;
		String hint = status;

		for (int i = 0; i < COLUMNS.length; i++) {
			int x = columnX(i);
			int top = columnY();
			Ui.round(g, x, top, cw, 24 + 5 * ROW, 9, panel);
			g.fill(x + 8, top + 8, x + 14, top + 14, accent);
			g.text(font, COLUMNS[i], x + 20, top + 7, light ? 0xFF000000 : 0xFFFFFFFF, false);
			for (int j = 0; j < GROUPS[i].length; j++) {
				PackMixer.Category c = GROUPS[i][j];
				int y = top + 22 + j * ROW;
				boolean over = Ui.inside(mouseX, mouseY, x + 4, y, cw - 8, ROW - 2);
				String chosen = state.chosen(c);
				Ui.round(g, x + 4, y, cw - 8, ROW - 2, 5, over ? hover : row);
				if (!chosen.isEmpty()) g.fill(x + 4, y + 4, x + 6, y + ROW - 6, accent);
				g.text(font, font.plainSubstrByWidth(c.title, cw - 30), x + 9, y + 5, chosen.isEmpty() ? text : accent, false);
				category = c;
				if (!chosen.isEmpty() && !chosen.equals(PackMixer.LOW_FIRE) && icon(chosen) != null) {
					icon(chosen).draw(g, x + cw - 22, y + 1, 16);
				} else {
					g.text(font, "=", x + cw - 15, y + 5, 0xFF777788, false);
				}
				if (over) hint = c.title + ": " + name(chosen);
			}
		}

		g.text(font, hint, (width - font.width(hint)) / 2, columnY() - 14, 0xFFFFFFFF, true);
		int y = columnY() + 130;
		for (int i = 0; i < State.ACCENTS.length; i++) {
			Ui.round(g, dotX(i), y, 10, 10, 3, State.ACCENTS[i]);
		}
		for (int i = 0; i < BOTTOM.length; i++) {
			Ui.button(g, font, BOTTOM[i], bottomX(i), y + 16, 60, 18, i == 0 ? accent : panel, i == 0 ? 0xFF000000 : text);
		}
	}

	private boolean clickMenu(double mx, double my) {
		int cw = columnWidth() - 6;
		for (int i = 0; i < COLUMNS.length; i++) {
			for (int j = 0; j < GROUPS[i].length; j++) {
				if (Ui.inside(mx, my, columnX(i) + 4, columnY() + 22 + j * ROW, cw - 8, ROW - 2)) {
					category = GROUPS[i][j];
					picking = true;
					onlyFavorites = false;
					query = "";
					scroll = 0;
					rebuildWidgets();
					return true;
				}
			}
		}
		int y = columnY() + 130;
		for (int i = 0; i < State.ACCENTS.length; i++) {
			if (Ui.inside(mx, my, dotX(i), y, 10, 10)) {
				state.data.put("accent", String.valueOf(i));
				state.save();
				return true;
			}
		}
		for (int i = 0; i < BOTTOM.length; i++) {
			if (Ui.inside(mx, my, bottomX(i), y + 16, 60, 18)) {
				bottom(i);
				return true;
			}
		}
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		if (!picking) {
			drawMenu(g, mouseX, mouseY);
			super.extractRenderState(g, mouseX, mouseY, delta);
			return;
		}
		boolean light = state.light();
		int bg = light ? 0xC8F2F3F8 : 0xB40E1018;
		int cell = light ? 0x90BCC2D4 : 0x70343A4C;
		int text = light ? 0xFF151A24 : 0xFFE8EAF0;
		int accent = state.accent();

		Ui.round(g, x0, y0, w, h, 10, bg);
		Ui.round(g, x0 + 2, y0 + 20, SIDE - 4, h - 54, 7, light ? 0x50FFFFFF : 0x40000000);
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
			boolean over = Ui.inside(mouseX, mouseY, cx, cy, CELL - 2, CELL - 2);
			if (pack.equals(state.chosen(category))) Ui.round(g, cx - 1, cy - 1, CELL, CELL, 7, accent);
			Ui.round(g, cx, cy, CELL - 2, CELL - 2, 6, over ? (light ? 0xFFDDE1EE : 0xFF3A4258) : (light ? 0xFFC9CEDB : 0xFF1C202C));
			if (pack.equals(PackMixer.LOW_FIRE)) {
				g.fill(cx + 6, cy + 18, cx + 22, cy + 22, 0xFFFF9A1F);
			} else if (pack.isEmpty()) {
				g.text(font, "—", cx + 11, cy + 10, text, false);
			} else {
				icon(pack).draw(g, cx + 2, cy + 2, 24);
			}
			if (favorites.contains(pack)) g.fill(cx + 22, cy + 2, cx + 26, cy + 6, 0xFFFFD83D);
			if (Ui.inside(mouseX, mouseY, cx, cy, CELL - 2, CELL - 2)) hovered = pack;
		}

		// правая панель: крупное превью
		String shown = hovered != null ? hovered : state.chosen(category);
		int px = x0 + w - RIGHT;
		Ui.round(g, px, y0 + 24, 84, 84, 8, cell);
		if (!shown.isEmpty() && !shown.equals(PackMixer.LOW_FIRE) && icon(shown) != null) {
			icon(shown).draw(g, px + 10, y0 + 34, 64);
		}
		g.text(font, font.plainSubstrByWidth(name(shown), 84), px, y0 + 112, text, false);
		Ui.button(g, font, "Редактор", px, y0 + 126, 84, 16, cell, text);

		Ui.button(g, font, "Назад", x0 + 6, y0 + h - 32, 70, 18, cell, text);
		Ui.button(g, font, "Применить", x0 + 80, y0 + h - 32, 80, 18, accent, 0xFF000000);
		g.text(font, category.title, x0 + 168, y0 + h - 27, accent, false);
		g.text(font, font.plainSubstrByWidth(status, w - 8), x0 + 4, y0 + h - 11, text, false);

		super.extractRenderState(g, mouseX, mouseY, delta);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x();
		double my = event.y();

		if (!picking) {
			return clickMenu(mx, my) || super.mouseClicked(event, doubleClick);
		}
		if (Ui.inside(mx, my, x0 + 6, y0 + h - 32, 70, 18)) {
			picking = false;
			rebuildWidgets();
			return true;
		}
		if (Ui.inside(mx, my, x0 + 80, y0 + h - 32, 80, 18)) {
			status = state.apply();
			return true;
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
				if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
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
			default -> state.data.put("light", String.valueOf(!state.light()));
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
