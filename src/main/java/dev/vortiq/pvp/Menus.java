package dev.vortiq.pvp;

import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/** Chest screens used as menus. Nothing can be taken out of them. */
public final class Menus {
	private Menus() {
	}

	private static final class Screen extends ChestMenu {
		private final BiConsumer<Integer, Integer> onClick;

		Screen(int id, Inventory inv, SimpleContainer box, BiConsumer<Integer, Integer> onClick) {
			super(MenuType.GENERIC_9x6, id, inv, box, 6);
			this.onClick = onClick;
		}

		@Override
		public void clicked(int slot, int button, ContainerInput input, Player player) {
			if (slot >= 0 && slot < 54 && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
				onClick.accept(slot, button);
			}
			// Undo whatever the client predicted.
			player.containerMenu.sendAllDataToRemote();
		}

		@Override
		public ItemStack quickMoveStack(Player player, int slot) {
			return ItemStack.EMPTY;
		}
	}

	private static void open(ServerPlayer p, String title, SimpleContainer box, BiConsumer<Integer, Integer> onClick) {
		p.openMenu(new SimpleMenuProvider((id, inv, player) -> new Screen(id, inv, box, onClick), Util.text(title)));
	}

	private static ItemStack glint(ItemStack s, boolean on) {
		if (on) s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return s;
	}

	public static void main(ServerPlayer p) {
		SimpleContainer box = new SimpleContainer(54);
		for (Mode m : Mode.values()) box.setItem(11 + m.ordinal(), Util.named(m.icon, m.title, "Set up a match"));
		box.setItem(29, Util.named("anvil", "Kit Editor"));
		box.setItem(31, Util.named("clock", "Statistics"));
		box.setItem(33, Util.named("written_book", "Get the guide book"));
		box.setItem(49, Util.named("oak_door", "Return to lobby"));
		open(p, "PvP Practice", box, (slot, button) -> {
			if (slot >= 11 && slot <= 15) setup(p, Mode.values()[slot - 11]);
			else if (slot == 29) editor(p, Game.profile(p).mode);
			else if (slot == 31) stats(p);
			else if (slot == 33) {
				p.getInventory().add(Game.guideBook());
				p.closeContainer();
			} else if (slot == 49) Game.toLobby(p);
		});
	}

	public static void setup(ServerPlayer p, Mode mode) {
		Profile pr = Game.profile(p);
		pr.mode = mode;
		SimpleContainer box = new SimpleContainer(54);
		box.setItem(4, Util.named(mode.icon, mode.title));
		for (int i = 0; i < 2; i++) box.setItem(11 + i * 4, glint(Util.named("map", "Map: " + mode.maps[i]), pr.map == i));
		String[] wool = {"lime_wool", "yellow_wool", "orange_wool", "red_wool"};
		for (Difficulty d : Difficulty.values()) {
			box.setItem(19 + d.ordinal() * 2, glint(Util.named(wool[d.ordinal()], d.title()), pr.difficulty == d));
		}
		box.setItem(30, Util.named("chest", "Kit: " + pr.kit(mode).name, "Click to switch kit"));
		box.setItem(32, Util.named(pr.playerMatch ? "player_head" : "zombie_head",
				pr.playerMatch ? "Player match" : "Bot match", "Click to switch"));
		box.setItem(40, Util.named("emerald_block", "START"));
		box.setItem(45, Util.named("arrow", "Back"));
		box.setItem(53, Util.named("anvil", "Edit kit"));
		open(p, mode.title + " setup", box, (slot, button) -> {
			if (slot == 11 || slot == 15) pr.map = slot == 11 ? 0 : 1;
			else if (slot >= 19 && slot <= 25 && slot % 2 == 1) pr.difficulty = Difficulty.values()[(slot - 19) / 2];
			else if (slot == 30) pr.selected.put(mode, (pr.selected.getOrDefault(mode, 0) + 1) % pr.kits.get(mode).size());
			else if (slot == 32) pr.playerMatch = !pr.playerMatch;
			else if (slot == 40) {
				Game.save(p);
				p.closeContainer();
				if (pr.playerMatch) p.sendSystemMessage(Util.text("Challenge someone with /cpvp duel <name>"));
				else Game.startBot(p);
				return;
			} else if (slot == 45) {
				main(p);
				return;
			} else if (slot == 53) {
				editor(p, mode);
				return;
			} else return;
			Game.save(p);
			setup(p, mode);
		});
	}

	// ---- Kit editor ----

	/** Screen slot to kit slot: three inventory rows, the hotbar, then armour and offhand. */
	private static int kitSlot(int screen) {
		if (screen < 27) return screen + 9;
		if (screen < 36) return screen - 27;
		return screen;
	}

	public static void editor(ServerPlayer p, Mode mode) {
		if (Game.match(p.getUUID()) != null) {
			p.sendSystemMessage(Util.text("Return to the lobby to edit kits."));
			return;
		}
		editor(p, mode, -1);
	}

	private static void editor(ServerPlayer p, Mode mode, int held) {
		Profile pr = Game.profile(p);
		pr.mode = mode;
		Kits.Kit kit = pr.kit(mode);
		SimpleContainer box = new SimpleContainer(54);
		for (int i = 0; i < Kits.SIZE; i++) {
			int k = kitSlot(i);
			ItemStack s = kit.items[k].copy();
			if (k == held) s = s.isEmpty() ? Util.named("lime_stained_glass_pane", "Selected (empty)") : glint(s, true);
			box.setItem(i, s);
		}
		box.setItem(42, Util.named("paper", "Rows: inventory, hotbar, armour, offhand", "Left-click: pick up / swap", "Right-click: edit slot"));
		List<Kits.Kit> list = pr.kits.get(mode);
		box.setItem(45, Util.named("arrow", "Back"));
		box.setItem(46, Util.named("chest", "Kit " + (pr.selected.getOrDefault(mode, 0) + 1) + "/" + list.size() + ": " + kit.name, "Click for next kit", "/cpvp kit rename <name>"));
		box.setItem(47, Util.named("writable_book", "Duplicate kit"));
		box.setItem(48, Util.named("barrier", "Delete kit"));
		box.setItem(49, Util.named("grindstone", "Restore default items"));
		box.setItem(50, Util.named("emerald", "Save", "Changes also save as you make them"));
		box.setItem(53, Util.named(mode.icon, mode.title, "Click to edit the next mode"));
		open(p, "Kit: " + mode.title, box, (slot, button) -> {
			int sel = pr.selected.getOrDefault(mode, 0);
			if (slot < Kits.SIZE) {
				int k = kitSlot(slot);
				if (button == 1) {
					slotOptions(p, mode, k);
				} else if (held < 0) {
					editor(p, mode, k);
				} else {
					ItemStack a = kit.items[held];
					kit.items[held] = kit.items[k];
					kit.items[k] = a;
					Game.save(p);
					editor(p, mode, -1);
				}
				return;
			}
			if (slot == 45) {
				main(p);
				return;
			}
			if (slot == 46) pr.selected.put(mode, (sel + 1) % list.size());
			else if (slot == 47 && list.size() < Profile.MAX_KITS) {
				list.add(kit.copy(kit.name + " copy"));
				pr.selected.put(mode, list.size() - 1);
			} else if (slot == 48) {
				list.remove(sel);
				if (list.isEmpty()) list.add(Kits.defaults(p.level().getServer(), mode));
				pr.selected.put(mode, 0);
			} else if (slot == 49) {
				Kits.Kit d = Kits.defaults(p.level().getServer(), mode);
				System.arraycopy(d.items, 0, kit.items, 0, Kits.SIZE);
			} else if (slot == 50) {
				p.sendSystemMessage(Util.text("Kit saved."));
			} else if (slot == 53) {
				Game.save(p);
				editor(p, Mode.values()[(mode.ordinal() + 1) % Mode.values().length], -1);
				return;
			}
			Game.save(p);
			editor(p, mode, -1);
		});
	}

	private static final String[] ENCHANTS = {"sharpness", "knockback", "fire_aspect", "sweeping_edge", "protection",
			"blast_protection", "projectile_protection", "fire_protection", "feather_falling", "thorns", "unbreaking",
			"mending", "power", "punch", "flame", "infinity", "efficiency", "quick_charge"};

	private static void slotOptions(ServerPlayer p, Mode mode, int k) {
		Kits.Kit kit = Game.profile(p).kit(mode);
		ItemStack item = kit.items[k];
		if (item.isEmpty()) {
			picker(p, mode, k, 0);
			return;
		}
		SimpleContainer box = new SimpleContainer(54);
		box.setItem(4, item.copy());
		int[] deltas = {-16, -1, 1, 16};
		int[] spots = {10, 11, 15, 16};
		for (int i = 0; i < 4; i++) box.setItem(spots[i], Util.named(deltas[i] < 0 ? "red_dye" : "lime_dye", "Count " + (deltas[i] > 0 ? "+" : "") + deltas[i]));
		var registry = p.level().getServer().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		for (int i = 0; i < ENCHANTS.length; i++) {
			var holder = registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(ENCHANTS[i])));
			int lvl = EnchantmentHelper.getItemEnchantmentLevel(holder, item);
			box.setItem(18 + i, glint(Util.named("book", ENCHANTS[i].replace('_', ' ') + ": " + lvl, "Click to raise, past max removes"), lvl > 0));
		}
		box.setItem(45, Util.named("arrow", "Back"));
		box.setItem(49, Util.named("chest", "Replace item"));
		box.setItem(53, Util.named("lava_bucket", "Delete item"));
		open(p, "Edit slot", box, (slot, button) -> {
			int delta = slot == 10 ? -16 : slot == 11 ? -1 : slot == 15 ? 1 : slot == 16 ? 16 : 0;
			if (delta != 0) {
				item.setCount(Math.max(1, Math.min(item.getMaxStackSize(), item.getCount() + delta)));
			} else if (slot >= 18 && slot < 18 + ENCHANTS.length) {
				var holder = registry.getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(ENCHANTS[slot - 18])));
				EnchantmentHelper.updateEnchantments(item, e -> {
					int next = e.getLevel(holder) + 1;
					e.set(holder, next > holder.value().getMaxLevel() ? 0 : next);
				});
			} else if (slot == 45) {
				editor(p, mode, -1);
				return;
			} else if (slot == 49) {
				picker(p, mode, k, 0);
				return;
			} else if (slot == 53) {
				kit.items[k] = ItemStack.EMPTY;
				Game.save(p);
				editor(p, mode, -1);
				return;
			} else return;
			Game.save(p);
			slotOptions(p, mode, k);
		});
	}

	private static void picker(ServerPlayer p, Mode mode, int k, int page) {
		List<ItemStack> all = Kits.catalog();
		int pages = (all.size() + 44) / 45;
		SimpleContainer box = new SimpleContainer(54);
		for (int i = 0; i < 45 && page * 45 + i < all.size(); i++) box.setItem(i, all.get(page * 45 + i).copy());
		box.setItem(45, Util.named("arrow", "Back"));
		box.setItem(53, Util.named("spectral_arrow", "Page " + (page + 1) + "/" + pages));
		open(p, "Choose an item", box, (slot, button) -> {
			if (slot < 45 && page * 45 + slot < all.size()) {
				Game.profile(p).kit(mode).items[k] = all.get(page * 45 + slot).copy();
				Game.save(p);
				editor(p, mode, -1);
			} else if (slot == 45) editor(p, mode, -1);
			else if (slot == 53) picker(p, mode, k, (page + 1) % pages);
		});
	}

	// ---- Statistics ----

	public static List<String> summary(Profile pr, String suffix) {
		long matches = pr.get("matches" + suffix), wins = pr.get("wins" + suffix);
		return List.of("Matches: " + matches, "Wins: " + wins, "Losses: " + pr.get("losses" + suffix),
				"Kills: " + pr.get("kills" + suffix), "Deaths: " + pr.get("deaths" + suffix),
				"Win rate: " + (matches == 0 ? 0 : wins * 100 / matches) + "%", "Fight time: " + pr.get("ticks" + suffix) / 20 + "s");
	}

	public static void stats(ServerPlayer p) {
		Profile pr = Game.profile(p);
		SimpleContainer box = new SimpleContainer(54);
		box.setItem(4, Util.named("clock", "Overall", summary(pr, "").toArray(String[]::new)));
		for (Mode m : Mode.values()) {
			box.setItem(11 + m.ordinal(), Util.named(m.icon, m.title, summary(pr, "." + m.id()).toArray(String[]::new)));
			// One row of markers per difficulty, under each mode.
			for (Difficulty d : Difficulty.values()) {
				long n = pr.get("beaten." + m.id() + "." + d.name());
				box.setItem(20 + d.ordinal() * 9 + m.ordinal(), Util.named(n > 0 ? "lime_dye" : "gray_dye",
						d.title() + (n > 0 ? " beaten x" + n : " not beaten")));
			}
		}
		box.setItem(45, Util.named("arrow", "Back"));
		open(p, "Statistics", box, (slot, button) -> {
			if (slot == 45) main(p);
		});
	}
}
