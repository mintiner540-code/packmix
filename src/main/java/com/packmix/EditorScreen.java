package com.packmix;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import com.mojang.blaze3d.platform.InputConstants;

import javax.imageio.ImageIO;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Пиксельный редактор: ЛКМ рисует, ПКМ стирает. */
public class EditorScreen extends Screen {
	private static final int[] PALETTE = {
		0xFFFFFFFF, 0xFFBBBBBB, 0xFF666666, 0xFF000000, 0xFFFF3B3B, 0xFFFF9A1F, 0xFFFFE066, 0xFF7CDB4A,
		0xFF1F8F4E, 0xFF33DDFF, 0xFF3D6BFF, 0xFF1B2A6B, 0xFF9B4BFF, 0xFFFF6BD1, 0xFF8B5A2B, 0xFF4A2F18};

	private final Screen parent;
	private final PackMixer.Category category;
	private final String path;
	private final Icon image;
	private int color = PALETTE[9];
	private String status = "ЛКМ рисовать, ПКМ стереть";
	private int cx, cy, size;

	EditorScreen(Screen parent, PackMixer.Category category, String path, Icon image) {
		super(Component.literal("Редактор"));
		this.parent = parent;
		this.category = category;
		this.path = path;
		this.image = image;
	}

	@Override
	protected void init() {
		size = Math.max(1, Math.min(height - 40, 192) / image.res) * image.res;
		cx = (width - size - 100) / 2;
		cy = (height - size) / 2;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
		g.fill(0, 0, width, height, 0xE0101218);
		int cell = size / image.res;
		for (int y = 0; y < image.res; y++) {
			for (int x = 0; x < image.res; x++) {
				g.fill(cx + x * cell, cy + y * cell, cx + (x + 1) * cell, cy + (y + 1) * cell, (x + y) % 2 == 0 ? 0xFF3A3D45 : 0xFF2C2F36);
			}
		}
		image.draw(g, cx, cy, size);
		int px = cx + size + 12;
		for (int i = 0; i < PALETTE.length; i++) {
			int x = px + (i % 4) * 20;
			int y = cy + (i / 4) * 20;
			g.fill(x, y, x + 18, y + 18, PALETTE[i]);
			if (PALETTE[i] == color) Ui.frame(g, x - 1, y - 1, 20, 20, 0xFFFFFFFF);
		}
		Ui.button(g, font, "Сохранить копию", px, cy + 88, 90, 18, 0xFF3DA9F5, 0xFF000000);
		Ui.button(g, font, "Назад", px, cy + 110, 90, 18, 0xFF252D3D, 0xFFFFFFFF);
		g.text(font, status, cx, Math.max(2, cy - 12), 0xFFFFFFFF, false);
		super.extractRenderState(g, mouseX, mouseY, delta);
	}

	private boolean paint(MouseButtonEvent event) {
		if (!Ui.inside(event.x(), event.y(), cx, cy, size, size)) return false;
		int cell = size / image.res;
		int x = (int) (event.x() - cx) / cell;
		int y = (int) (event.y() - cy) / cell;
		image.pixels[y * image.res + x] = event.button() == InputConstants.MOUSE_BUTTON_LEFT ? color : 0;
		return true;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (paint(event)) return true;
		int px = cx + size + 12;
		for (int i = 0; i < PALETTE.length; i++) {
			if (Ui.inside(event.x(), event.y(), px + (i % 4) * 20, cy + (i / 4) * 20, 18, 18)) {
				color = PALETTE[i];
				return true;
			}
		}
		if (Ui.inside(event.x(), event.y(), px, cy + 88, 90, 18)) {
			save();
			return true;
		}
		if (Ui.inside(event.x(), event.y(), px, cy + 110, 90, 18)) {
			onClose();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return paint(event);
	}

	private void save() {
		try {
			var out = new BufferedImage(image.res, image.res, BufferedImage.TYPE_INT_ARGB);
			out.setRGB(0, 0, image.res, image.res, image.pixels, 0, image.res);
			var bytes = new ByteArrayOutputStream();
			ImageIO.write(out, "png", bytes);
			String name = PackMixer.savePack(State.packsDir(), path, bytes.toByteArray());
			var state = new State();
			state.data.put(category.name(), name);
			state.save();
			status = "Сохранено как " + name + ". Вернись и нажми «Применить»";
		} catch (IOException e) {
			status = "Ошибка: " + e.getMessage();
		}
	}

	@Override
	public void onClose() {
		// родительское меню создаём заново, чтобы оно увидело новый пак
		minecraft.gui.setScreen(parent instanceof PackMixScreen ? new PackMixScreen() : parent);
	}
}
