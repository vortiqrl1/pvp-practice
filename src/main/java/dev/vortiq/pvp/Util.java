package dev.vortiq.pvp;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.state.BlockState;

/** Registry lookups by id, so the code does not depend on constant names. */
public final class Util {
	private Util() {
	}

	public static Item item(String id) {
		return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
	}

	public static String itemId(ItemStack stack) {
		return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	public static ItemStack stack(String id, int count) {
		return new ItemStack(item(id), count);
	}

	public static BlockState block(String id) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.parse(id)).defaultBlockState();
	}

	public static ItemStack named(String id, String name, String... lore) {
		ItemStack s = stack(id, 1);
		s.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		if (lore.length > 0) {
			List<Component> lines = new ArrayList<>();
			for (String l : lore) lines.add(Component.literal(l));
			s.set(DataComponents.LORE, new ItemLore(lines));
		}
		return s;
	}

	public static ItemStack enchant(MinecraftServer server, ItemStack s, String id, int level) {
		var registry = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
		var key = ResourceKey.create(Registries.ENCHANTMENT, Identifier.parse(id));
		s.enchant(registry.getOrThrow(key), level);
		return s;
	}

	public static ItemStack potion(String itemId, String potionId, int count) {
		ItemStack s = stack(itemId, count);
		var holder = BuiltInRegistries.POTION.get(Identifier.parse(potionId)).orElseThrow();
		s.set(DataComponents.POTION_CONTENTS, new PotionContents(holder));
		return s;
	}

	public static MobEffectInstance effect(String id, int ticks, int amplifier) {
		return new MobEffectInstance(BuiltInRegistries.MOB_EFFECT.get(Identifier.parse(id)).orElseThrow(), ticks, amplifier);
	}

	public static Component text(String s) {
		return Component.literal(s);
	}
}
