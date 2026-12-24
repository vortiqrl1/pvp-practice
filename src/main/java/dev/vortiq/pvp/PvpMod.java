package dev.vortiq.pvp;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.MessageArgument;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PvpMod implements ModInitializer {
	public static final Logger LOG = LoggerFactory.getLogger("pvppractice");
	public static final String WORLD_NAME = "PVP PRACTICE WORLD";
	/** True only in the practice world, so other saves are never touched. */
	private static boolean active;

	public static Path dataDir(MinecraftServer server) {
		return server.getWorldPath(LevelResource.ROOT).resolve("pvppractice");
	}

	public static void run(MinecraftServer server, String command) {
		server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), command);
	}

	private static void setup(MinecraftServer server) {
		run(server, "function pvp:setup/rules");
		run(server, "function pvp:setup/forceload");
		run(server, "scoreboard objectives add pvp.cfg dummy");
		Path marker = dataDir(server).resolve("built");
		if (Files.exists(marker)) return;
		Arenas.loadChunks(server.overworld(), 0, 0, 23);
		run(server, "function pvp:build/lobby");
		Game.resetArenas(server, true);
		try {
			Files.createDirectories(marker.getParent());
			Files.writeString(marker, "1");
		} catch (IOException e) {
			LOG.error("Could not write the world marker", e);
		}
	}

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			Game.reset();
			Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
			active = !Boolean.getBoolean("pvppractice.off") && (Files.exists(dataDir(server).resolve("built"))
					|| root.getFileName() != null && root.getFileName().toString().equals(WORLD_NAME));
			if (!active) return;
			setup(server);
			if (System.getenv("PVP_SELFTEST") != null) SelfTest.start();
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (!active) return;
			// Tells the data pack's mod-free game to stand down.
			if (server.getTickCount() < 5 || server.getTickCount() % 20 == 0) run(server, "scoreboard players set #mod pvp.cfg 1");
			Game.tick(server);
			SelfTest.tick(server);
			if (server.getTickCount() % 5 != 0) return;
			for (ServerPlayer p : server.getPlayerList().getPlayers()) {
				if (Game.match(p.getUUID()) != null) continue;
				for (Mode m : Mode.values()) {
					if (Math.abs(p.getX() - Arenas.portalX(m) - 0.5) < 1.5 && Math.abs(p.getZ() - Arenas.PORTAL_Z - 0.5) < 0.8
							&& Math.abs(p.getY() - Arenas.FLOOR - 1) < 2) {
						p.teleportTo(p.getX(), p.getY(), Arenas.PORTAL_Z + 2.5);
						Menus.setup(p, m);
					}
				}
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (active) server.execute(() -> Game.toLobby(handler.player));
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) ->
				!active || Game.allowDamage(entity, source.getEntity() instanceof LivingEntity l ? l : null));
		ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> !active || Game.allowDeath(entity));
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (!active || !(player instanceof ServerPlayer p) || Game.match(p.getUUID()) != null) return InteractionResult.PASS;
			var pos = hit.getBlockPos();
			for (Arenas.Station s : Arenas.STATIONS) {
				if (pos.getX() == s.x() && pos.getZ() == s.z() && pos.getY() == Arenas.FLOOR + 1) {
					station(p, s.menu());
					return InteractionResult.SUCCESS;
				}
			}
			return InteractionResult.PASS;
		});
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (!active || !(player instanceof ServerPlayer p) || Game.match(p.getUUID()) != null) return InteractionResult.PASS;
			String id = Util.itemId(p.getItemInHand(hand));
			if (id.equals("compass")) Menus.main(p);
			else if (id.equals("anvil")) Menus.editor(p, Game.profile(p).mode);
			else return InteractionResult.PASS;
			return InteractionResult.SUCCESS;
		});
		CommandRegistrationCallback.EVENT.register((dispatcher, registry, env) -> dispatcher.register(commands()));
	}

	private static void station(ServerPlayer p, String which) {
		switch (which) {
			case "kit" -> Menus.editor(p, Game.profile(p).mode);
			case "maps", "difficulty" -> Menus.setup(p, Game.profile(p).mode);
			case "stats" -> Menus.stats(p);
			default -> {
				p.getInventory().setItem(8, Game.guideBook());
				p.sendSystemMessage(Util.text("The guide book is in hotbar slot 9."));
			}
		}
	}

	private static LiteralArgumentBuilder<CommandSourceStack> cmd(String name, Consumer<ServerPlayer> action) {
		return Commands.literal(name).executes(ctx -> player(ctx.getSource(), action));
	}

	private static int player(CommandSourceStack source, Consumer<ServerPlayer> action) {
		ServerPlayer p = source.getPlayer();
		if (!active || p == null) {
			source.sendFailure(Util.text("PvP Practice only runs for players in the world named " + WORLD_NAME + "."));
			return 0;
		}
		action.accept(p);
		return 1;
	}

	private static LiteralArgumentBuilder<CommandSourceStack> commands() {
		var root = cmd("cpvp", Menus::main);
		root.then(cmd("help", p -> p.sendSystemMessage(Util.text(
				"/cpvp menu | lobby | reset | restart | maps | difficulty | stats | crystal | sword | axe | pot | bow | kit [rename <name>] | duel <name> | accept"))));
		root.then(cmd("menu", Menus::main));
		root.then(cmd("lobby", Game::toLobby));
		root.then(cmd("reset", p -> {
			Game.toLobby(p);
			Game.resetArenas(p.level().getServer(), true);
			p.sendSystemMessage(Util.text("All free arenas rebuilt."));
		}));
		root.then(cmd("restart", Game::startBot));
		root.then(cmd("start", Game::startBot));
		root.then(cmd("maps", p -> Menus.setup(p, Game.profile(p).mode)));
		root.then(cmd("difficulty", p -> Menus.setup(p, Game.profile(p).mode)));
		root.then(cmd("stats", p -> {
			Menus.stats(p);
			p.sendSystemMessage(Util.text(String.join("  ", Menus.summary(Game.profile(p), ""))));
		}));
		for (Mode m : Mode.values()) root.then(cmd(m.id(), p -> Menus.setup(p, m)));
		var kit = cmd("kit", p -> Menus.editor(p, Game.profile(p).mode));
		kit.then(Commands.literal("rename").then(Commands.argument("name", MessageArgument.message()).executes(ctx -> {
			String name = MessageArgument.getMessage(ctx, "name").getString();
			return player(ctx.getSource(), p -> {
				Profile pr = Game.profile(p);
				pr.kit(pr.mode).name = name.substring(0, Math.min(24, name.length()));
				Game.save(p);
				p.sendSystemMessage(Util.text("Renamed your " + pr.mode.title + " kit."));
			});
		})));
		root.then(kit);
		root.then(Commands.literal("duel").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
			ServerPlayer other = EntityArgument.getPlayer(ctx, "player");
			return player(ctx.getSource(), p -> {
				if (other == p) {
					p.sendSystemMessage(Util.text("Pick another player."));
					return;
				}
				Game.challenges.put(other.getUUID(), p.getUUID());
				Profile pr = Game.profile(p);
				other.sendSystemMessage(Util.text(p.getScoreboardName() + " challenges you to " + pr.mode.title + ". Type /cpvp accept"));
				p.sendSystemMessage(Util.text("Challenge sent."));
			});
		})));
		root.then(cmd("accept", p -> {
			var id = Game.challenges.remove(p.getUUID());
			ServerPlayer challenger = id == null ? null : p.level().getServer().getPlayerList().getPlayer(id);
			if (challenger == null) p.sendSystemMessage(Util.text("No challenge waiting."));
			else Game.startDuel(challenger, p);
		}));
		return root;
	}
}
