package com.kalasawa.sacredsouls.client;

import net.minecraft.client.CameraType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import com.kalasawa.sacredsouls.skill.SkillConfig;
import com.kalasawa.sacredsouls.skill.SkillHandler;
import com.kalasawa.sacredsouls.title.SoulTitle;
import com.kalasawa.sacredsouls.title.TitleManager;

/**
 * Starts a real client, makes the player Spirit King and casts every skill and then the ultimate, taking a run of
 * screenshots of each from a fixed camera so CI can turn them into GIF previews.
 */
public class SkillCaptureTest implements FabricClientGameTest {
	private static final String[] SKILLS = {"fire", "light", "water", "death", "darkness", "lightning", "ice", "blood"};

	@Override
	public void runTest(ClientGameTestContext context) {
		// A CI runner draws in software: load a small world slowly in a tiny window so the load does not time out.
		context.runOnClient(client -> {
			client.options.framerateLimit().set(20);
			client.options.renderDistance().set(3);
		});
		context.getInput().resizeWindow(320, 240);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getClientWorld().waitForChunksRender();
			context.getInput().resizeWindow(640, 360);
			world.getServer().runCommand("time set 6000");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("difficulty normal");
			world.getServer().runCommand("execute as @a at @s run tp @s ~ ~ ~ 0 10");
			world.getServer().runOnServer(server -> {
				SkillConfig.ultimateRadius = 26;
				SkillConfig.ultimateStorm = false;
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				TitleManager.grant(player, SoulTitle.SPIRIT_KING, null);
			});
			context.runOnClient(client -> client.options.hideGui = true);
			context.waitTicks(20);

			// Camera for the spirit skills: behind and above the caster, looking down the line they aim along.
			world.getServer().runCommand("execute as @a at @s run summon armor_stand ~-6 ~7 ~-12 "
					+ "{Tags:[\"cam\"],NoGravity:1b,Invisible:1b,Invulnerable:1b,Rotation:[-20f,22f]}");
			context.waitTicks(5);
			useCamera(context);

			for (String skill : SKILLS) {
				world.getServer().runCommand("kill @e[type=zombie]");
				world.getServer().runCommand("execute as @a at @s run summon zombie ~ ~ ~12 "
						+ "{NoAI:1b,PersistenceRequired:1b,Silent:1b}");
				context.waitTicks(5);
				world.getServer().runOnServer(server -> {
					ServerPlayer player = server.getPlayerList().getPlayers().get(0);
					player.setHealth(player.getMaxHealth());
					SkillHandler.resetCooldowns(player);
					SkillHandler.tryCast(player, skill);
				});
				for (int frame = 0; frame < 26; frame++) {
					context.waitTicks(3);
					context.takeScreenshot(String.format("skill_%s_%02d", skill, frame));
				}
				context.waitTicks(40);
			}

			// The ultimate is much bigger: see it from far back and high up, with more of the world drawn.
			world.getServer().runCommand("kill @e[type=zombie]");
			// Cast it on untouched ground, away from the holes the other skills left.
			world.getServer().runCommand("execute as @a at @s run spreadplayers ~80 ~ 0 1 false @s");
			// Draw (and track entities) further first, so the far camera stand is known to the client.
			context.runOnClient(client -> {
				client.setCameraEntity(client.player);
				client.options.renderDistance().set(6);
			});
			context.waitTicks(60);
			world.getServer().runCommand("kill @e[type=armor_stand,tag=cam]");
			world.getServer().runCommand("execute as @a at @s run summon armor_stand ~ ~24 ~-40 "
					+ "{Tags:[\"cam\"],NoGravity:1b,Invisible:1b,Invulnerable:1b,Rotation:[0f,18f]}");
			// Waiting for every far chunk to draw takes too long in software; give it a few seconds instead.
			context.waitTicks(100);
			useCamera(context);
			context.waitTicks(5);
			world.getServer().runOnServer(server -> {
				ServerPlayer player = server.getPlayerList().getPlayers().get(0);
				SkillHandler.resetCooldowns(player);
				SkillHandler.tryCast(player, "king");
			});
			for (int frame = 0; frame < 70; frame++) {
				context.waitTicks(5);
				context.takeScreenshot(String.format("skill_king_%02d", frame));
			}
		}
	}

	/** Looks through the invisible camera armor stand (the only armor stand in the world). */
	private static void useCamera(ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.options.setCameraType(CameraType.FIRST_PERSON);
			boolean found = false;
			for (Entity entity : client.level.entitiesForRendering()) {
				if (entity.getType() == EntityType.ARMOR_STAND) { // scoreboard tags are not sent to the client
					client.setCameraEntity(entity);
					found = true;
				}
			}
			System.out.println("sacredsouls capture camera found: " + found);
		});
	}
}
