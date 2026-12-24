package dev.vortiq.pvp;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;

/** Kit slots 0-8 hotbar, 9-35 inventory, 36 helmet, 37 chest, 38 legs, 39 boots, 40 offhand. */
public final class Kits {
	public static final int SIZE = 41;

	public static final class Kit {
		public String name;
		public final ItemStack[] items = new ItemStack[SIZE];

		public Kit(String name) {
			this.name = name;
			for (int i = 0; i < SIZE; i++) items[i] = ItemStack.EMPTY;
		}

		public Kit copy(String newName) {
			Kit k = new Kit(newName);
			for (int i = 0; i < SIZE; i++) k.items[i] = items[i].copy();
			return k;
		}
	}

	private Kits() {
	}

	public static Kit defaults(MinecraftServer server, Mode mode) {
		Kit k = new Kit("Default");
		ItemStack[] it = k.items;
		String tier = mode == Mode.CRYSTAL || mode == Mode.POT ? "netherite" : "diamond";
		String[] armor = {"helmet", "chestplate", "leggings", "boots"};
		for (int i = 0; i < 4; i++) {
			it[36 + i] = Util.stack(tier + "_" + armor[i], 1);
			Util.enchant(server, it[36 + i], i == 2 && mode == Mode.CRYSTAL ? "blast_protection" : "protection", 4);
		}
		ItemStack sword = Util.enchant(server, Util.stack(tier + "_sword", 1), "sharpness", 5);
		switch (mode) {
			case SWORD -> {
				it[0] = sword;
				it[1] = Util.stack("golden_apple", 8);
				it[8] = Util.stack("cooked_beef", 64);
			}
			case AXE -> {
				it[0] = sword;
				it[1] = Util.enchant(server, Util.stack("diamond_axe", 1), "sharpness", 5);
				it[2] = Util.stack("bow", 1);
				it[3] = Util.stack("crossbow", 1);
				it[4] = Util.stack("golden_apple", 8);
				it[9] = Util.stack("arrow", 16);
				it[40] = Util.stack("shield", 1);
			}
			case POT -> {
				it[0] = sword;
				it[1] = Util.stack("golden_apple", 8);
				it[2] = Util.potion("potion", "strong_strength", 1);
				it[3] = Util.potion("potion", "strong_swiftness", 1);
				it[8] = Util.stack("cooked_beef", 64);
				for (int i = 4; i < 36; i++) {
					if (i != 8) it[i] = Util.potion("splash_potion", "strong_healing", 1);
				}
			}
			case BOW -> {
				it[0] = Util.enchant(server, Util.enchant(server, Util.stack("bow", 1), "power", 3), "infinity", 1);
				it[1] = Util.stack("golden_apple", 4);
				it[9] = Util.stack("arrow", 64);
			}
			case CRYSTAL -> {
				it[0] = sword;
				it[1] = Util.stack("end_crystal", 64);
				it[2] = Util.stack("obsidian", 64);
				it[3] = Util.stack("golden_apple", 64);
				it[4] = Util.stack("ender_pearl", 16);
				it[5] = Util.stack("respawn_anchor", 64);
				it[6] = Util.stack("glowstone", 64);
				it[7] = Util.enchant(server, Util.stack("netherite_pickaxe", 1), "efficiency", 5);
				for (int i = 8; i < 18; i++) it[i] = Util.stack("totem_of_undying", 1);
				it[40] = Util.stack("totem_of_undying", 1);
			}
		}
		return k;
	}

	/** Items offered by the kit editor's picker. */
	public static List<ItemStack> catalog() {
		List<ItemStack> out = new ArrayList<>();
		for (String tier : new String[]{"netherite", "diamond", "iron"}) {
			for (String piece : new String[]{"sword", "axe", "pickaxe", "helmet", "chestplate", "leggings", "boots"}) {
				out.add(Util.stack(tier + "_" + piece, 1));
			}
		}
		for (String id : new String[]{"bow", "crossbow", "shield", "trident", "mace", "elytra", "totem_of_undying"}) {
			out.add(Util.stack(id, 1));
		}
		for (String id : new String[]{"golden_apple", "enchanted_golden_apple", "cooked_beef", "ender_pearl", "arrow",
				"spectral_arrow", "end_crystal", "obsidian", "respawn_anchor", "glowstone", "experience_bottle", "cobweb",
				"oak_planks", "cobblestone", "tnt", "flint_and_steel", "water_bucket", "lava_bucket", "wind_charge"}) {
			ItemStack s = Util.stack(id, 1);
			s.setCount(s.getMaxStackSize());
			out.add(s);
		}
		for (String p : new String[]{"strong_healing", "strong_strength", "strong_swiftness", "long_fire_resistance",
				"strong_regeneration", "strong_poison", "strong_slowness", "strong_harming", "strong_leaping"}) {
			out.add(Util.potion("splash_potion", p, 1));
			out.add(Util.potion("potion", p, 1));
		}
		out.add(Util.potion("tipped_arrow", "strong_slowness", 16));
		out.add(Util.potion("tipped_arrow", "strong_harming", 16));
		return out;
	}
}
