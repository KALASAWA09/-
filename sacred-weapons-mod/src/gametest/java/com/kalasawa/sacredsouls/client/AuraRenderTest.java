package com.kalasawa.sacredsouls.client;

import net.minecraft.client.CameraType;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Starts a real client, puts each guard aura on the player and takes a screenshot of it from the front and back. */
public class AuraRenderTest implements FabricClientGameTest {
	private static final String[] ELEMENTS = {"light", "fire", "water", "death", "darkness", "lightning", "ice", "blood"};

	@Override
	public void runTest(ClientGameTestContext context) {
		// A CI runner draws in software: load a small world slowly in a tiny window so the server thread is not
		// starved and the load does not time out, then use a bigger window for the screenshots.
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
			context.runOnClient(client -> {
				client.options.hideGui = true;
				client.player.setYRot(0);
				client.player.setXRot(10);
				client.player.yBodyRot = 0;
				client.player.yBodyRotO = 0;
				client.player.yHeadRot = 0;
			});
			for (String element : ELEMENTS) {
				context.runOnClient(client -> AuraRenderer.show(client.player.getId(), element, 100000));
				context.waitTicks(30);
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
				context.waitTicks(2);
				context.takeScreenshot("aura_" + element + "_front");
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_BACK));
				context.waitTicks(2);
				context.takeScreenshot("aura_" + element + "_back");
				// Frames for a looping GIF of the animation, from the front.
				context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
				for (int frame = 0; frame < 20; frame++) {
					context.waitTicks(2);
					context.takeScreenshot(String.format("anim_%s_%02d", element, frame));
				}
				context.runOnClient(client -> AuraRenderer.show(client.player.getId(), element, 0));
			}
		}
	}
}
