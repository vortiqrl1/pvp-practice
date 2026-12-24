package dev.vortiq.pvp;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** A player's saved kits, statistics and menu choices. Stored as JSON in the world folder. */
public final class Profile {
	public static final int MAX_KITS = 7;

	public final Map<Mode, List<Kits.Kit>> kits = new EnumMap<>(Mode.class);
	public final Map<Mode, Integer> selected = new EnumMap<>(Mode.class);
	/** Keys such as "matches", "wins.sword", "beaten.sword.EXPERT", "ticks.axe". */
	public JsonObject stats = new JsonObject();

	public Mode mode = Mode.SWORD;
	public int map = 0;
	public Difficulty difficulty = Difficulty.NORMAL;
	public boolean playerMatch = false;

	public Kits.Kit kit(Mode m) {
		return kits.get(m).get(selected.getOrDefault(m, 0));
	}

	public void add(String key, long amount) {
		stats.addProperty(key, get(key) + amount);
	}

	public long get(String key) {
		return stats.has(key) ? stats.get(key).getAsLong() : 0;
	}

	public static Profile load(MinecraftServer server, UUID id) {
		Profile p = new Profile();
		Path file = file(server, id);
		var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		if (Files.exists(file)) {
			try {
				JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
				p.stats = root.getAsJsonObject("stats");
				p.difficulty = Difficulty.valueOf(root.get("difficulty").getAsString());
				for (Mode m : Mode.values()) {
					JsonObject mo = root.getAsJsonObject("kits").getAsJsonObject(m.name());
					if (mo == null) continue;
					List<Kits.Kit> list = new ArrayList<>();
					for (JsonElement e : mo.getAsJsonArray("list")) {
						JsonObject ko = e.getAsJsonObject();
						Kits.Kit k = new Kits.Kit(ko.get("name").getAsString());
						for (var slot : ko.getAsJsonObject("items").entrySet()) {
							ItemStack.CODEC.parse(ops, slot.getValue()).result()
									.ifPresent(s -> k.items[Integer.parseInt(slot.getKey())] = s);
						}
						list.add(k);
					}
					if (!list.isEmpty()) {
						p.kits.put(m, list);
						p.selected.put(m, Math.min(mo.get("selected").getAsInt(), list.size() - 1));
					}
				}
			} catch (Exception e) {
				PvpMod.LOG.error("Could not read {}; keeping a .broken copy", file, e);
				try {
					Files.copy(file, file.resolveSibling(id + ".broken"), StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException ignored) {
					// the original error is already logged
				}
			}
		}
		for (Mode m : Mode.values()) {
			p.kits.computeIfAbsent(m, x -> new ArrayList<>(List.of(Kits.defaults(server, x))));
		}
		return p;
	}

	public void save(MinecraftServer server, UUID id) {
		var ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
		JsonObject root = new JsonObject();
		root.add("stats", stats);
		root.addProperty("difficulty", difficulty.name());
		JsonObject all = new JsonObject();
		for (Mode m : Mode.values()) {
			JsonObject mo = new JsonObject();
			mo.addProperty("selected", selected.getOrDefault(m, 0));
			JsonArray list = new JsonArray();
			for (Kits.Kit k : kits.get(m)) {
				JsonObject ko = new JsonObject();
				ko.addProperty("name", k.name);
				JsonObject items = new JsonObject();
				for (int i = 0; i < Kits.SIZE; i++) {
					if (k.items[i].isEmpty()) continue;
					final int slot = i;
					ItemStack.CODEC.encodeStart(ops, k.items[i]).result().ifPresent(j -> items.add("" + slot, j));
				}
				ko.add("items", items);
				list.add(ko);
			}
			mo.add("list", list);
			all.add(m.name(), mo);
		}
		root.add("kits", all);
		try {
			Path file = file(server, id);
			Files.createDirectories(file.getParent());
			Path tmp = file.resolveSibling(id + ".tmp");
			Files.writeString(tmp, root.toString());
			Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			PvpMod.LOG.error("Could not save player data", e);
		}
	}

	private static Path file(MinecraftServer server, UUID id) {
		return PvpMod.dataDir(server).resolve("players").resolve(id + ".json");
	}
}
