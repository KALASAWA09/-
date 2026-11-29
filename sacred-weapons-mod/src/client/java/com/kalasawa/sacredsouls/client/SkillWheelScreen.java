package com.kalasawa.sacredsouls.client;

import java.util.List;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import com.kalasawa.sacredsouls.skill.Skill;
import com.kalasawa.sacredsouls.spirit.Spirit;

/**
 * Hold the skill key: a ring of the bound spirit's four skills (or the eight spirit skills), pixel style. Point at one and let go to pick it.
 * The Spirit King's own skill sits in the middle.
 */
public class SkillWheelScreen extends Screen {
	private static final int INNER = 30;
	private static final int OUTER = 74;
	private static final int CELL = 2;
	private static final int SEGMENT = 0xC8121216;
	private static final int SEGMENT_HOVER = 0xE0968773;
	private static final int SEGMENT_LOCKED = 0xA00A0A0C;

	private final List<Skill> available;
	/** The skills round the ring: a spirit's four (its own, then the three branches), or all eight spirit skills. */
	private final List<Skill> ring = new java.util.ArrayList<>();
	private final double seg;
	private Skill hovered;
	/** Cached strips {left, top, right, color}, relative to the centre. */
	private List<int[]> shape;
	private int shapeHover = -2;
	private boolean shapeKing;

	public SkillWheelScreen() {
		super(Component.translatable("gui.sacredsouls.skill_wheel"));
		this.available = SkillClient.available();
		this.hovered = SkillClient.current();
		com.kalasawa.sacredsouls.soul.SoulData soul = SacredSoulsClient.localSoul();
		List<Spirit> held = soul.spirits();
		if (!held.isEmpty() && !available.contains(Skill.KING)) {
			// Three branch slots, each led by the first held spirit that has that branch (the core while none has),
			// then the original skill of every held spirit.
			for (com.kalasawa.sacredsouls.spirit.Branch branch : com.kalasawa.sacredsouls.spirit.Branch.values()) {
				List<Spirit> members = soul.fusion(branch);
				ring.add(Skill.of(members.isEmpty() ? held.get(0) : members.get(0), branch));
			}
			for (Spirit spirit : held) {
				ring.add(Skill.of(spirit));
			}
		} else {
			for (Spirit spirit : Spirit.values()) {
				ring.add(Skill.of(spirit));
			}
		}
		this.seg = 360.0 / ring.size();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		// No blur or dimming, so the world stays visible behind the wheel.
	}

	@Override
	public void tick() {
		if (!SkillClient.keyPhysicallyDown()) {
			if (hovered != null && available.contains(hovered)) {
				SkillClient.selected = hovered;
			}
			SkillClient.wheelClosed();
			onClose();
		}
	}

	private Skill skillAt(int index) {
		return ring.get(index);
	}

	/** Segment under an angle measured clockwise from straight up. */
	private int segment(double degrees) {
		return Math.min(ring.size() - 1, (int) Math.floor(((degrees + seg / 2) % 360 + 360) % 360 / seg));
	}

	private static double angleOf(double dx, double dy) {
		return (Math.toDegrees(Math.atan2(dx, -dy)) + 360) % 360;
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		super.render(graphics, mouseX, mouseY, partialTick);
		int cx = this.width / 2;
		int cy = this.height / 2;
		double mx = mouseX - cx;
		double my = mouseY - cy;
		double distance = Math.sqrt(mx * mx + my * my);
		if (distance < INNER - 4) {
			hovered = available.contains(Skill.KING) ? Skill.KING : hovered;
		} else if (distance > 6) {
			hovered = skillAt(segment(angleOf(mx, my)));
		}
		int hoverIndex = hovered == null ? -1 : ring.indexOf(hovered);

		// The ring and the middle disc, as pixel cells merged into horizontal strips. The strips only
		// change when the pointed segment changes, so they are built once and reused every frame.
		if (shape == null || shapeHover != hoverIndex || shapeKing != (hovered == Skill.KING)) {
			shape = buildShape(hoverIndex, hovered == Skill.KING);
			shapeHover = hoverIndex;
			shapeKing = hovered == Skill.KING;
		}
		for (int[] strip : shape) {
			graphics.fill(cx + strip[0], cy + strip[1], cx + strip[2], cy + strip[1] + CELL, strip[3]);
		}
		if (available.contains(Skill.KING)) {
			drawIcon(graphics, Skill.KING, cx, cy - 6, true);
		}
		for (int i = 0; i < ring.size(); i++) {
			Skill skill = skillAt(i);
			double angle = Math.toRadians(i * seg);
			double r = (INNER + OUTER) / 2.0 + (i == hoverIndex ? 5 : 0);
			int x = cx + (int) Math.round(Math.sin(angle) * r);
			int y = cy - (int) Math.round(Math.cos(angle) * r);
			drawIcon(graphics, skill, x, y, available.contains(skill));
		}
		// The name and state of the pointed skill, below the wheel.
		if (hovered != null) {
			int textY = cy + OUTER + 12;
			graphics.drawCenteredString(this.font, hovered.displayName(), cx, textY, SkillClient.color(hovered));
			Component state;
			if (!available.contains(hovered)) {
				state = hovered.spirit == null ? Component.translatable("gui.sacredsouls.skill_king_only")
						: hovered.branch != null ? Component.translatable("gui.sacredsouls.skill_needs_branch",
								com.kalasawa.sacredsouls.item.ModItems.BRANCH_ITEMS.get(hovered.spirit).get(hovered.branch).getName())
						: Component.translatable("gui.sacredsouls.skill_needs_branches", hovered.spirit.displayName());
			} else {
				long left = SkillClient.remaining(hovered);
				state = left > 0 ? Component.translatable("gui.sacredsouls.skill_wait", SkillClient.seconds(left))
						: Component.translatable("gui.sacredsouls.skill_ready");
				if (hovered.branch != null) {
					List<Spirit> members = SacredSoulsClient.localSoul().fusion(hovered.branch);
					if (members.size() > 1) {
						net.minecraft.network.chat.MutableComponent line = com.kalasawa.sacredsouls.skill.Fusion.tier(members.size()).copy().append(" · ");
						for (int i = 0; i < members.size(); i++) {
							line.append(i == 0 ? Component.empty() : Component.literal(" + ")).append(members.get(i).displayName());
						}
						graphics.drawCenteredString(this.font, line, cx, textY + 22, 0xFFFFC860);
					}
				}
			}
			graphics.drawCenteredString(this.font, state, cx, textY + 11, 0xFFD8D8E0);
		}
	}

	private List<int[]> buildShape(int hoverIndex, boolean kingHovered) {
		List<int[]> strips = new java.util.ArrayList<>();
		boolean king = available.contains(Skill.KING);
		int reach = OUTER + 6;
		for (int py = -reach; py <= reach; py += CELL) {
			int runStart = 0;
			int runColor = 0;
			for (int px = -reach; px <= reach + CELL; px += CELL) {
				int color = px > reach ? 0 : cellColor(px, py, hoverIndex, king, kingHovered);
				if (color != runColor) {
					if (runColor != 0) {
						strips.add(new int[] {runStart, py, px, runColor});
					}
					runStart = px;
					runColor = color;
				}
			}
		}
		return strips;
	}

	/** The colour of one pixel cell, or 0 where nothing is drawn. */
	private int cellColor(int px, int py, int hoverIndex, boolean king, boolean kingHovered) {
		double d = Math.sqrt(px * px + py * py);
		if (king && px >= -INNER + 6 && px <= INNER - 6 && py >= -INNER + 6 && py <= INNER - 6
				&& px * px + py * py <= (INNER - 6) * (INNER - 6)) {
			return kingHovered ? SEGMENT_HOVER : SEGMENT;
		}
		double angle = angleOf(px, py);
		int index = segment(angle);
		boolean hover = index == hoverIndex;
		double outer = OUTER + (hover ? 5 : 0);
		double inner = INNER + (hover ? 5 : 0);
		if (d < inner || d > outer) {
			return 0;
		}
		double offset = ((angle + seg / 2) % seg + seg) % seg;
		if (offset < 2.0 || offset > seg - 2.0) {
			return 0; // The thin gap between segments.
		}
		boolean unlocked = available.contains(skillAt(index));
		return hover ? SEGMENT_HOVER : unlocked ? SEGMENT : SEGMENT_LOCKED;
	}

	private void drawIcon(GuiGraphics graphics, Skill skill, int x, int y, boolean unlocked) {
		int left = x - 11;
		int top = y - 11;
		graphics.fill(left - 1, top - 1, left + 23, top + 23, unlocked ? SkillClient.color(skill) : 0xFF404040);
		graphics.fill(left, top, left + 22, top + 22, 0xFF0C0C0E);
		graphics.renderItem(SkillClient.icon(skill), left + 3, top + 3);
		if (!unlocked) {
			graphics.fill(left, top, left + 22, top + 22, 0xD0000000);
			// A small padlock.
			graphics.fill(left + 13, top + 13, left + 20, top + 19, 0xFFC8AA3C);
			graphics.fill(left + 14, top + 10, left + 15, top + 13, 0xFFC8AA3C);
			graphics.fill(left + 18, top + 10, left + 19, top + 13, 0xFFC8AA3C);
			graphics.fill(left + 14, top + 9, left + 19, top + 10, 0xFFC8AA3C);
			return;
		}
		long remaining = SkillClient.remaining(skill);
		if (remaining > 0) {
			int cover = (int) Math.ceil(22.0 * Math.min(1.0, remaining / (double) Math.max(1, skill.cooldownTicks)));
			graphics.fill(left, top + 22 - cover, left + 22, top + 22, 0xA0000000);
			String text = SkillClient.seconds(remaining);
			graphics.drawString(this.font, text, left + 22 - this.font.width(text), top + 14, 0xFFFFFFFF);
		}
	}
}
