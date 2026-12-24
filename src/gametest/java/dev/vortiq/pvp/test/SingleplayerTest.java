package dev.vortiq.pvp.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.vortiq.pvp.Game;
import dev.vortiq.pvp.Mode;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.inventory.ContainerInput;

/** Opens the shipped world in singleplayer and plays through it on a real client. */
public class SingleplayerTest implements FabricClientGameTest {
	private final List<String> results = new ArrayList<>();
	private final Path out = Path.of(System.getenv("PVP_OUT"));
	private ClientGameTestContext context;
	private TestSingleplayerContext game;

	@Override
	public void runTest(ClientGameTestContext context) {
		this.context = context;
		TestWorldSave save;
		try (TestSingleplayerContext scratch = context.worldBuilder().create()) {
			save = scratch.getWorldSave();
		}
		replace(save.getSaveDirectory(), Path.of(System.getenv("PVP_WORLD")));
		try {
		try (TestSingleplayerContext opened = save.open()) {
			game = opened;
			play();
			features();
		}
		// Reopen the world to prove kits and statistics were saved to disk.
		try (TestSingleplayerContext reopened = save.open()) {
			game = reopened;
			persistence();
		}
		// And once more with the mod switched off: the data pack on its own.
		System.setProperty("pvppractice.off", "true");
		replace(save.getSaveDirectory(), Path.of(System.getenv("PVP_WORLD")));
		try (TestSingleplayerContext plain = save.open()) {
			game = plain;
			dataPackOnly();
		} finally {
			System.clearProperty("pvppractice.off");
		}
		} finally {
			try {
				Files.write(out.resolve("singleplayer.txt"), results);
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
		if (results.stream().anyMatch(r -> r.startsWith("FAIL"))) throw new AssertionError(String.join("\n", results));
	}

	private void play() {
		context.waitTicks(120);
		check("saved world opens with you in the lobby", server(p -> Math.abs(p.getX() - 0.5) < 2 && Math.abs(p.getZ() - 0.5) < 2
				&& p.getInventory().getItem(0).getItem().toString().contains("compass")));
		shot("lobby");

		command("cpvp sword");
		check("match setup menu opens", menuOpen());
		shot("setup-menu");
		click(40);
		context.waitTicks(40);
		check("START begins a bot match", server(p -> Game.match(p.getUUID()) != null && Game.match(p.getUUID()).bot != null));
		String firstBot = server(p -> Game.match(p.getUUID()) == null || Game.match(p.getUUID()).bot == null
				? "none" : Game.match(p.getUUID()).bot.entity.getStringUUID());
		context.waitTicks(30);
		shot("sword-fight");
		context.waitTicks(100);
		check("bot reaches and hits you", server(p -> p.getHealth() < p.getMaxHealth() || Game.match(p.getUUID()) == null));

		command("cpvp lobby");
		context.waitTicks(20);
		check("lobby return ends the match and clears the kit", server(p -> Game.match(p.getUUID()) == null
				&& p.getInventory().getItem(2).isEmpty() && p.getInventory().getItem(39).isEmpty()));
		check("statistics recorded", server(p -> Game.profile(p).get("matches") >= 1));

		command("cpvp restart");
		context.waitTicks(40);
		check("a new bot spawns on the next match", server(p -> Game.match(p.getUUID()) != null && Game.match(p.getUUID()).bot != null
				&& !Game.match(p.getUUID()).bot.entity.getStringUUID().equals(firstBot)));
		command("cpvp lobby");
		context.waitTicks(20);

		command("cpvp kit");
		check("kit editor opens", menuOpen());
		shot("kit-editor");
		close();
		command("cpvp stats");
		shot("statistics");
		close();

		context.getInput().pressKey(InputConstants.KEY_M);
		context.waitTicks(20);
		check("M key opens the menu", menuOpen());
		close();

		for (Mode mode : Mode.values()) {
			command("cpvp " + mode.id());
			click(40);
			context.waitTicks(95);
			check(mode.title + " match runs", server(p -> Game.match(p.getUUID()) != null || Game.profile(p).get("matches." + mode.id()) > 0));
			shot(mode.id() + "-arena");
			command("cpvp lobby");
			context.waitTicks(20);
		}
	}

	private void features() {
		// Walk into the sword arch.
		server(p -> { p.teleportTo(-7.5, 65, -17.5); return true; });
		context.waitTicks(20);
		check("walking through an arch opens match setup", menuOpen());
		close();

		// Right-click the kit editor station.
		server(p -> { p.teleportTo(-13.5, 65, 6.5); return true; });
		context.waitTicks(10);
		context.runOnClient(client -> client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(new Vec3(-13.5, 66, 8.5), Direction.UP, new BlockPos(-14, 65, 8), false)));
		context.waitTicks(20);
		check("kit editor station opens the editor", menuOpen());
		close();

		command("cpvp sword");
		close();
		command("cpvp kit");
		click(29, 1); // empty third hotbar slot: item picker
		click(0, 0);  // first item: netherite sword
		close();
		command("cpvp kit rename Tester");
		check("item added in the kit editor", server(p -> holds(Game.profile(p).kit(Mode.SWORD).items[2], "netherite_sword")));

		long wins = server(p -> Game.profile(p).get("wins"));
		command("cpvp restart");
		context.waitTicks(100);
		check("custom kit is used in the match", server(p -> holds(p.getInventory().getItem(2), "netherite_sword")));
		server(p -> {
			var match = Game.match(p.getUUID());
			if (match != null && match.bot != null) match.bot.entity.hurtServer(p.level(), p.damageSources().playerAttack(p), 1000);
			return true;
		});
		context.waitTicks(30);
		check("beating the bot records a win", server(p -> Game.match(p.getUUID()) == null && Game.profile(p).get("wins") == wins + 1));

		long losses = server(p -> Game.profile(p).get("losses"));
		command("cpvp restart");
		context.waitTicks(100);
		server(p -> p.hurtServer(p.level(), p.damageSources().genericKill(), 10000));
		context.waitTicks(30);
		check("dying records a loss and returns you to the lobby alive", server(p -> p.isAlive()
				&& Game.match(p.getUUID()) == null && Game.profile(p).get("losses") == losses + 1 && Math.abs(p.getX() - 0.5) < 2));
	}

	private void persistence() {
		context.waitTicks(100);
		check("kit name, items and statistics survive reopening the world", server(p -> Game.profile(p).kit(Mode.SWORD).name.equals("Tester")
				&& holds(Game.profile(p).kit(Mode.SWORD).items[2], "netherite_sword") && Game.profile(p).get("wins") >= 1));
	}

	private void dataPackOnly() {
		context.waitTicks(200);
		check("data pack alone: you get the menu book", server(p -> holds(p.getInventory().getItem(0), "written_book")));
		command("trigger pvp set 12");
		context.waitTicks(120);
		check("data pack alone: sword match starts with a kit and a bot", server(p -> p.entityTags().contains("pvp.match")
				&& holds(p.getInventory().getItem(0), "diamond_sword"))
				&& data("if entity @e[tag=pvp.bot]"));
		shot("datapack-fight");
		game.getServer().runCommand("kill @e[tag=pvp.bot]");
		context.waitTicks(30);
		check("data pack alone: beating the bot counts a win", data("if score @a[limit=1] pvp.wins matches 1")
				&& server(p -> !p.entityTags().contains("pvp.match")));
		command("trigger pvp set 15");
		context.waitTicks(100);
		command("trigger pvp set 1");
		check("data pack alone: return to lobby removes the bot", !data("if entity @e[tag=pvp.bot]")
				&& server(p -> !p.entityTags().contains("pvp.match")));
	}

	/** Runs an execute condition and reports whether it held. */
	private boolean data(String condition) {
		game.getServer().runCommand("setblock 0 100 0 air");
		game.getServer().runCommand("execute " + condition + " run setblock 0 100 0 gold_block");
		context.waitTicks(2);
		return game.getServer().computeOnServer(s -> !s.overworld().getBlockState(new BlockPos(0, 100, 0)).isAir());
	}

	private static boolean holds(ItemStack stack, String id) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(id);
	}

	private void check(String name, boolean ok) {
		results.add((ok ? "PASS " : "FAIL ") + name);
	}

	private <T> T server(Function<ServerPlayer, T> read) {
		return game.getServer().computeOnServer(s -> read.apply(s.getPlayerList().getPlayers().get(0)));
	}

	private void command(String command) {
		context.runOnClient(client -> client.player.connection.sendCommand(command));
		context.waitTicks(15);
	}

	private boolean menuOpen() {
		return context.computeOnClient(client -> client.player.containerMenu != client.player.inventoryMenu);
	}

	private void click(int slot) {
		click(slot, 0);
	}

	private void click(int slot, int button) {
		context.runOnClient(client -> client.gameMode.handleContainerInput(
				client.player.containerMenu.containerId, slot, button, ContainerInput.PICKUP, client.player));
		context.waitTicks(5);
	}

	private void close() {
		context.runOnClient(client -> client.player.closeContainer());
		context.waitTicks(10);
	}

	private void shot(String name) {
		try {
			Files.copy(context.takeScreenshot(name), out.resolve(name + ".png"), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static void replace(Path target, Path source) {
		try (var old = Files.walk(target)) {
			for (Path p : old.sorted(java.util.Comparator.reverseOrder()).toList()) {
				if (!p.equals(target)) Files.delete(p);
			}
			try (var files = Files.walk(source)) {
				for (Path p : files.toList()) {
					if (!p.equals(source)) Files.copy(p, target.resolve(source.relativize(p)));
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
