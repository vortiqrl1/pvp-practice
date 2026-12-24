package dev.vortiq.pvp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** Build-server checks, only run when PVP_SELFTEST is set. Bots fight a stationary dummy. */
public final class SelfTest {
	private static final int CHECK = 100, FIGHT = 120, END = FIGHT + 400;
	private static final List<String> results = new ArrayList<>();
	private static final List<Bot> bots = new ArrayList<>();
	private static final List<Husk> dummies = new ArrayList<>();
	private static final float[] damage = new float[Mode.values().length];
	private static int ticks = -1;

	private SelfTest() {
	}

	private static void check(String name, boolean ok) {
		results.add((ok ? "PASS " : "FAIL ") + name);
	}

	public static void start() {
		ticks = 0;
	}

	public static void tick(MinecraftServer server) {
		if (ticks < 0) return;
		ServerLevel level = server.overworld();
		try {
			ticks++;
			if (ticks == CHECK) checks(server, level);
			if (ticks == FIGHT) {
				for (Mode m : Mode.values()) {
					Arenas.Arena a = new Arenas.Arena(m, 0);
					Husk dummy = new Husk(EntityTypes.HUSK, level);
					dummy.snapTo(a.cx() - 2.5, Arenas.FLOOR + 1, a.cz() + 0.5, -90, 0);
					dummy.setNoAi(true);
					dummy.setPersistenceRequired();
					dummy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
					dummy.setHealth(1000);
					level.addFreshEntity(dummy);
					dummies.add(dummy);
					bots.add(Bot.spawn(level, m, Difficulty.EXPERT, new Vec3(a.cx() + 5.5, Arenas.FLOOR + 1, a.cz() + 0.5), 90));
				}
			}
			if (ticks > FIGHT) {
				for (int i = 0; i < bots.size(); i++) {
					Husk d = dummies.get(i);
					bots.get(i).tick(d);
					damage[i] += 1000 - d.getHealth();
					d.setHealth(1000);
					if (bots.get(i).entity.isAlive()) bots.get(i).entity.setHealth(20);
				}
			}
			if (ticks == END) {
				for (int i = 0; i < bots.size(); i++) {
					check(bots.get(i).mode + " bot damages its target (total " + damage[i] + ")", damage[i] > 0);
				}
				for (Mode m : Mode.values()) Arenas.clearEntities(level, new Arenas.Arena(m, 0));
				Game.resetArenas(server, true);
				finish(server);
			}
		} catch (Throwable t) {
			PvpMod.LOG.error("Self test failed", t);
			check("self test: " + t, false);
			finish(server);
		}
	}

	private static boolean command(MinecraftServer server, ServerLevel level, String condition) {
		BlockPos flag = new BlockPos(0, 100, 0);
		level.setBlock(flag, Util.block("air"), 3);
		PvpMod.run(server, "execute " + condition + " run setblock 0 100 0 gold_block");
		boolean ok = !level.getBlockState(flag).isAir();
		level.setBlock(flag, Util.block("air"), 3);
		return ok;
	}

	private static void checks(MinecraftServer server, ServerLevel level) throws IOException {
		check("lobby built", !level.getBlockState(new BlockPos(0, Arenas.FLOOR, 0)).isAir());
		check("lobby sign has text", command(server, level, "if data block -2 65 -3 front_text{messages:[\"PVP PRACTICE\"]}"));
		check("world data pack loaded", command(server, level, "if score #boot pvp.cfg matches 0"));

		for (Mode m : Mode.values()) {
			for (int map = 0; map < 2; map++) {
				Arenas.Arena a = new Arenas.Arena(m, map);
				BlockPos floor = new BlockPos(a.cx() + 3, Arenas.FLOOR, a.cz() + 3);
				var before = level.getBlockState(floor);
				level.setBlock(floor, Util.block("air"), 3);
				level.setBlock(floor.above(), Util.block("tnt"), 3);
				Arenas.build(server, a);
				check(m + " map " + map + " built and reset", !before.isAir() && level.getBlockState(floor) == before
						&& level.getBlockState(floor.above()).isAir());
			}
		}

		UUID id = UUID.randomUUID();
		Profile p = Profile.load(server, id);
		p.kit(Mode.AXE).name = "Mine";
		p.add("wins", 3);
		p.save(server, id);
		Profile q = Profile.load(server, id);
		boolean same = q.kit(Mode.AXE).name.equals("Mine") && q.get("wins") == 3;
		for (Mode m : Mode.values()) {
			for (int i = 0; i < Kits.SIZE; i++) same &= ItemStack.matches(p.kit(m).items[i], q.kit(m).items[i]);
		}
		check("kits and stats survive save and load", same);
		Files.delete(PvpMod.dataDir(server).resolve("players").resolve(id + ".json"));
		check("item catalog", !Kits.catalog().isEmpty());
		check("guide book", !Game.guideBook().isEmpty());

		// The data pack's bots, spawned the way it spawns them.
		for (Mode m : Mode.values()) {
			Arenas.Arena a = new Arenas.Arena(m, 0);
			PvpMod.run(server, "execute positioned " + (a.cx() + 6.5) + " 65 " + (a.cz() + 0.5) + " run function pvp:dp/spawn/" + m.id());
			boolean ok = false;
			for (Entity e : level.getAllEntities()) {
				if (a.contains(e.getX(), e.getY(), e.getZ()) && e.entityTags().contains("pvp.bot") && e instanceof LivingEntity l) {
					ok = !l.getMainHandItem().isEmpty();
				}
			}
			check("data pack " + m + " bot spawns with its weapon", ok);
			Arenas.clearEntities(level, a);
		}
	}

	private static void finish(MinecraftServer server) {
		ticks = -1;
		try {
			Files.write(Path.of("selftest.txt"), results);
		} catch (IOException e) {
			PvpMod.LOG.error("Could not write results", e);
		}
		server.halt(false);
	}
}
