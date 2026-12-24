package dev.vortiq.pvp;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Sessions, match flow and returning to the lobby. */
public final class Game {
	private static final int COUNTDOWN = 60;

	public static final class Match {
		public final Arenas.Arena arena;
		public final UUID first, second;
		public final Difficulty difficulty;
		public Bot bot;
		public int ticks;

		Match(Arenas.Arena arena, UUID first, UUID second, Difficulty difficulty) {
			this.arena = arena;
			this.first = first;
			this.second = second;
			this.difficulty = difficulty;
		}

		public boolean live() {
			return ticks > COUNTDOWN;
		}
	}

	private static final Map<UUID, Profile> profiles = new HashMap<>();
	private static final Map<UUID, Match> matches = new HashMap<>();
	/** Challenged player to challenger. */
	public static final Map<UUID, UUID> challenges = new HashMap<>();

	private Game() {
	}

	public static void reset() {
		profiles.clear();
		matches.clear();
		challenges.clear();
		Arenas.dirty.clear();
	}

	public static Profile profile(ServerPlayer p) {
		return profiles.computeIfAbsent(p.getUUID(), id -> Profile.load(p.level().getServer(), id));
	}

	public static void save(ServerPlayer p) {
		profile(p).save(p.level().getServer(), p.getUUID());
	}

	public static Match match(UUID id) {
		return matches.get(id);
	}

	private static boolean occupied(Arenas.Arena a) {
		return matches.values().stream().anyMatch(m -> m.arena.index() == a.index());
	}

	private static void clearPlayer(ServerPlayer p) {
		p.closeContainer();
		p.containerMenu.setCarried(ItemStack.EMPTY);
		p.getInventory().clearContent();
		p.removeAllEffects();
		p.setAbsorptionAmount(0);
		p.setHealth(p.getMaxHealth());
		p.getFoodData().setFoodLevel(20);
		p.getFoodData().setSaturation(5);
		p.clearFire();
		p.setDeltaMovement(Vec3.ZERO);
		p.fallDistance = 0;
	}

	private static void teleport(ServerPlayer p, double x, double y, double z, float yaw) {
		ServerLevel level = p.level().getServer().overworld();
		p.teleportTo(level, x, y, z, Set.of(), yaw, 0, true);
	}

	/** Ends anything the player is doing and puts them back in the lobby with a clean slate. */
	public static void toLobby(ServerPlayer p) {
		Match m = matches.get(p.getUUID());
		if (m != null) finish(p.level().getServer(), m, m.second == null ? null : other(m, p.getUUID()));
		else sendHome(p);
		resetArenas(p.level().getServer(), false);
	}

	private static void sendHome(ServerPlayer p) {
		clearPlayer(p);
		p.setGameMode(GameType.ADVENTURE);
		teleport(p, 0.5, Arenas.FLOOR + 1, 0.5, 180);
		p.getInventory().setItem(0, Util.named("compass", "PvP Menu", "Right-click"));
		p.getInventory().setItem(1, Util.named("anvil", "Kit Editor", "Right-click"));
		p.getInventory().setItem(8, guideBook());
	}

	/** Rebuilds every arena that was used (or all of them) and is not in use now. */
	public static void resetArenas(MinecraftServer server, boolean all) {
		for (Mode mode : Mode.values()) {
			for (int map = 0; map < 2; map++) {
				Arenas.Arena a = new Arenas.Arena(mode, map);
				if (!occupied(a) && (all || Arenas.dirty.contains(a.index()))) Arenas.build(server, a);
			}
		}
	}

	private static void enter(ServerPlayer p, Arenas.Arena a, boolean secondSide) {
		clearPlayer(p);
		p.setGameMode(GameType.SURVIVAL);
		double x = a.cx() + 0.5 + (secondSide ? a.spawnOffset() : -a.spawnOffset());
		teleport(p, x, Arenas.FLOOR + 1, a.cz() + 0.5, secondSide ? 90 : -90);
		Kits.Kit kit = profile(p).kit(a.mode());
		for (int i = 0; i < 36; i++) p.getInventory().setItem(i, kit.items[i].copy());
		// Inventory slots 36-39 run boots to helmet; kits are stored helmet first.
		for (int i = 0; i < 4; i++) p.getInventory().setItem(39 - i, kit.items[36 + i].copy());
		p.getInventory().setItem(40, kit.items[40].copy());
		p.getInventory().setSelectedSlot(0);
		p.sendSystemMessage(Util.text(a.mode().title + " on " + a.mode().maps[a.map()] + ". Kit: " + kit.name));
	}

	public static boolean startBot(ServerPlayer p) {
		Profile pr = profile(p);
		if (matches.containsKey(p.getUUID())) toLobby(p);
		Arenas.Arena a = new Arenas.Arena(pr.mode, pr.map);
		if (occupied(a)) {
			p.sendSystemMessage(Util.text("That map is in use. Pick the other one."));
			return false;
		}
		Arenas.build(p.level().getServer(), a);
		matches.put(p.getUUID(), new Match(a, p.getUUID(), null, pr.difficulty));
		enter(p, a, false);
		return true;
	}

	public static boolean startDuel(ServerPlayer challenger, ServerPlayer opponent) {
		Profile pr = profile(challenger);
		if (matches.containsKey(challenger.getUUID())) toLobby(challenger);
		if (matches.containsKey(opponent.getUUID())) toLobby(opponent);
		Arenas.Arena a = new Arenas.Arena(pr.mode, pr.map);
		if (occupied(a)) {
			challenger.sendSystemMessage(Util.text("That map is in use."));
			return false;
		}
		Arenas.build(challenger.level().getServer(), a);
		Match m = new Match(a, challenger.getUUID(), opponent.getUUID(), null);
		matches.put(m.first, m);
		matches.put(m.second, m);
		enter(challenger, a, false);
		enter(opponent, a, true);
		return true;
	}

	public static UUID other(Match m, UUID id) {
		return id.equals(m.first) ? m.second : m.first;
	}

	/** winner is a player id, or null when the bot won (or the bot match was left). */
	public static void finish(MinecraftServer server, Match m, UUID winner) {
		if (!matches.containsKey(m.first)) return;
		matches.remove(m.first);
		if (m.second != null) matches.remove(m.second);
		if (m.bot != null) m.bot.entity.discard();
		Arenas.dirty.add(m.arena.index());
		for (UUID id : m.second == null ? List.of(m.first) : List.of(m.first, m.second)) {
			ServerPlayer p = server.getPlayerList().getPlayer(id);
			Profile pr = p != null ? profile(p) : profiles.get(id);
			// Leaving during the countdown does not count as a match.
			if (pr != null && m.live()) {
				boolean won = id.equals(winner);
				String mode = m.arena.mode().id();
				for (String suffix : new String[]{"", "." + mode}) {
					pr.add("matches" + suffix, 1);
					pr.add((won ? "wins" : "losses") + suffix, 1);
					pr.add((won ? "kills" : "deaths") + suffix, 1);
					pr.add("ticks" + suffix, m.ticks - COUNTDOWN);
				}
				if (won && m.difficulty != null) pr.add("beaten." + mode + "." + m.difficulty.name(), 1);
				pr.save(server, id);
				if (p != null) p.sendSystemMessage(Util.text((won ? "Victory" : "Defeat") + " after " + (m.ticks - COUNTDOWN) / 20 + "s. /cpvp restart for a rematch."));
			}
			if (p != null) sendHome(p);
		}
		Arenas.clearEntities(server.overworld(), m.arena);
		resetArenas(server, false);
	}

	public static void tick(MinecraftServer server) {
		for (Match m : matches.values().stream().distinct().toList()) {
			ServerPlayer first = server.getPlayerList().getPlayer(m.first);
			ServerPlayer second = m.second == null ? null : server.getPlayerList().getPlayer(m.second);
			if (first == null || m.second != null && second == null) {
				finish(server, m, first != null ? m.first : second != null ? m.second : null);
				continue;
			}
			m.ticks++;
			for (ServerPlayer p : second == null ? List.of(first) : List.of(first, second)) {
				double sx = m.arena.cx() + 0.5 + (p == first ? -m.arena.spawnOffset() : m.arena.spawnOffset()), sz = m.arena.cz() + 0.5;
				// Hold players at their start point during the countdown, and keep them in the arena.
				if (!m.arena.contains(p.getX(), p.getY(), p.getZ()) || m.ticks < COUNTDOWN && p.distanceToSqr(sx, p.getY(), sz) > 1) {
					teleport(p, sx, Arenas.FLOOR + 1, sz, p == first ? -90 : 90);
				}
				if (m.ticks < COUNTDOWN && m.ticks % 20 == 1) p.sendOverlayMessage(Util.text("Starting in " + (COUNTDOWN - m.ticks + 19) / 20));
				if (m.ticks == COUNTDOWN) p.sendOverlayMessage(Util.text("FIGHT!"));
			}
			if (m.second == null) {
				if (m.ticks == 20) {
					Arenas.clearEntities(server.overworld(), m.arena);
					m.bot = Bot.spawn(server.overworld(), m.arena.mode(), m.difficulty,
							new Vec3(m.arena.cx() + 0.5 + m.arena.spawnOffset(), Arenas.FLOOR + 1, m.arena.cz() + 0.5), 90);
				}
				if (m.live() && m.bot != null) {
					if (!m.bot.entity.isAlive()) finish(server, m, m.first);
					else m.bot.tick(first);
				}
			}
		}
	}

	/** Returns false to cancel damage. */
	public static boolean allowDamage(LivingEntity victim, LivingEntity attacker) {
		if (victim instanceof ServerPlayer p) {
			Match m = matches.get(p.getUUID());
			return m != null && m.live();
		}
		for (Match m : matches.values()) {
			if (m.bot != null && m.bot.entity == victim) {
				if (!m.live()) return false;
				m.bot.onHurt(attacker);
			}
		}
		return true;
	}

	/** Returns false to cancel the death: matches end without a respawn screen or item drops. */
	public static boolean allowDeath(LivingEntity victim) {
		if (victim instanceof ServerPlayer p) {
			p.setHealth(p.getMaxHealth());
			Match m = matches.get(p.getUUID());
			if (m != null) finish(p.level().getServer(), m, m.second == null ? null : other(m, p.getUUID()));
			else sendHome(p);
			return false;
		}
		for (Match m : matches.values()) {
			if (m.bot != null && m.bot.entity == victim) {
				victim.setHealth(1);
				finish(m.bot.entity.level().getServer(), m, m.first);
				return false;
			}
		}
		return true;
	}

	public static ItemStack guideBook() {
		String[] pages = {
				"PVP PRACTICE\n\nWalk through an arch on the north side, or use the compass, to set up a match.",
				"SETUP\n\nPick map, difficulty, kit and match type, then press START.\n\nDifficulty: Easy, Normal, Hard, Expert.",
				"KIT EDITOR\n\nLeft-click a slot to pick it up and again to swap.\n\nRight-click a slot to change count, enchant or delete.",
				"KITS\n\nButtons save, copy, delete or restore kits. Rename with\n/cpvp kit rename <name>",
				"COMMANDS\n/cpvp menu\n/cpvp lobby\n/cpvp reset\n/cpvp restart\n/cpvp maps\n/cpvp difficulty\n/cpvp stats\n/cpvp crystal|sword|axe|pot|bow",
				"PLAYERS\n\nOpen to LAN. Everyone needs the mod.\n\n/cpvp duel <name>\n/cpvp accept",
				"KEYS\n\nM menu, K kits, H lobby, R rematch. Change them in Options, Controls.",
		};
		ItemStack book = Util.stack("written_book", 1);
		book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
				Filterable.passThrough("PvP Practice Guide"), "PvP Practice", 0,
				java.util.Arrays.stream(pages).map(s -> Filterable.passThrough(Util.text(s))).toList(), true));
		return book;
	}
}
