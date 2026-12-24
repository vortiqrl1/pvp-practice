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
import net.minecraft.server.level.ServerPlayer;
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
		try (TestSingleplayerContext opened = save.open()) {
			game = opened;
			play();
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
		context.runOnClient(client -> client.gameMode.handleContainerInput(
				client.player.containerMenu.containerId, slot, 0, ContainerInput.PICKUP, client.player));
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
