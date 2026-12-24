package dev.vortiq.pvp;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A training opponent: a piglin brute (not undead, so potions work normally) with its own
 * AI removed, wearing the mode's kit and driven from here once per tick.
 */
public final class Bot {
	public final PiglinBrute entity;
	public final Mode mode;
	public final Difficulty diff;
	private final ServerLevel level;
	private final Kits.Kit kit;
	private final ArrayDeque<Vec3> seen = new ArrayDeque<>();

	private int age, attackCooldown, healsLeft, healTicks, blockTicks, shieldDisabled, strafeDir = 1;
	private int crystalTimer, totemsLeft, totemTimer, drawTicks, pearlCooldown, hurtPause;
	private EndCrystal crystal;

	private Bot(ServerLevel level, PiglinBrute entity, Mode mode, Difficulty diff, Kits.Kit kit) {
		this.level = level;
		this.entity = entity;
		this.mode = mode;
		this.diff = diff;
		this.kit = kit;
		this.healsLeft = mode == Mode.POT ? diff.heals * 4 : diff.heals;
		this.totemsLeft = mode == Mode.CRYSTAL ? diff.totems : 0;
	}

	public static Bot spawn(ServerLevel level, Mode mode, Difficulty diff, Vec3 pos, float yaw) {
		PiglinBrute h = new PiglinBrute(EntityTypes.PIGLIN_BRUTE, level);
		h.snapTo(pos.x, pos.y, pos.z, yaw, 0);
		h.removeFreeWill();
		h.setImmuneToZombification(true);
		h.setPersistenceRequired();
		h.setCanPickUpLoot(false);
		h.setLeftHanded(false);
		h.addTag("pvp.bot");
		h.setCustomName(Util.text(diff.title() + " Bot"));
		h.setCustomNameVisible(true);
		Kits.Kit kit = Kits.defaults(level.getServer(), mode);
		EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
		for (int i = 0; i < 4; i++) h.setItemSlot(slots[i], kit.items[36 + i].copy());
		h.setItemSlot(EquipmentSlot.MAINHAND, kit.items[0].copy());
		if (mode == Mode.AXE || mode == Mode.SWORD && diff.block > 0.4) h.setItemSlot(EquipmentSlot.OFFHAND, Util.stack("shield", 1));
		for (EquipmentSlot s : EquipmentSlot.values()) h.setDropChance(s, 0);
		h.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
		h.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(1);
		h.setHealth(20);
		level.addFreshEntity(h);
		return new Bot(level, h, mode, diff, kit);
	}

	/** Called when the bot takes a hit, so knockback is not immediately overridden. */
	public void onHurt(LivingEntity attacker) {
		hurtPause = diff == Difficulty.EXPERT ? 4 : 7;
		if (blockTicks > 0 && attacker != null && Util.itemId(attacker.getMainHandItem()).endsWith("_axe")) {
			shieldDisabled = 100;
			stopBlocking();
		}
	}

	public void tick(LivingEntity target) {
		if (!entity.isAlive() || !target.isAlive()) return;
		age++;
		attackCooldown--;
		pearlCooldown--;
		shieldDisabled--;

		// Reaction time: the bot only knows where the target was a few ticks ago.
		seen.addLast(target.position());
		while (seen.size() > diff.reaction + 1) seen.removeFirst();
		Vec3 aim = seen.peekFirst();
		double dist = entity.distanceTo(target);
		if (mode == Mode.POT && age % 600 == 1) {
			entity.addEffect(Util.effect("strength", 600, 1));
			entity.addEffect(Util.effect("speed", 600, 1));
		}

		refillTotem();
		// Walk around cover with normal pathfinding until the target is visible.
		if (!entity.hasLineOfSight(target) && healTicks <= 0) {
			drawTicks = 0;
			stopBlocking();
			entity.stopUsingItem();
			entity.getNavigation().moveTo(target, 1.0 + diff.ordinal() * 0.15);
			return;
		}
		entity.getNavigation().stop();
		face(aim.add(0, 1.5, 0));
		if (heal(aim, dist)) return;
		switch (mode) {
			case BOW -> bow(target, aim, dist);
			case CRYSTAL -> crystal(target, aim, dist);
			default -> melee(target, aim, dist);
		}
	}

	private void face(Vec3 point) {
		Vec3 d = point.subtract(entity.getEyePosition());
		float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
		entity.setYRot(yaw);
		entity.setYHeadRot(yaw);
		entity.setYBodyRot(yaw);
		entity.setXRot(pitch);
	}

	/** forward and side are -1 to 1, relative to the direction of the target. */
	private void move(Vec3 aim, double forward, double side, double scale) {
		if (hurtPause > 0) {
			hurtPause--;
			return;
		}
		Vec3 to = aim.subtract(entity.position()).multiply(1, 0, 1);
		if (to.lengthSqr() < 1.0e-4) return;
		to = to.normalize();
		Vec3 right = new Vec3(-to.z, 0, to.x);
		Vec3 want = to.scale(forward).add(right.scale(side));
		if (want.lengthSqr() > 1) want = want.normalize();
		want = want.scale(diff.speed * scale * (mode == Mode.POT ? 1.3 : 1));
		Vec3 now = entity.getDeltaMovement();
		entity.setSprinting(forward > 0.5);
		entity.setDeltaMovement(want.x, now.y, want.z);
		if (entity.horizontalCollision && entity.onGround()) entity.jumpFromGround();
	}

	private double strafe() {
		if (age % 14 == 0 && entity.getRandom().nextDouble() < 0.5) strafeDir = -strafeDir;
		if (entity.horizontalCollision) strafeDir = -strafeDir;
		return strafeDir * diff.strafe;
	}

	private void hold(ItemStack stack) {
		if (!entity.getMainHandItem().is(stack.getItem())) entity.setItemSlot(EquipmentSlot.MAINHAND, stack.copy());
	}

	private void swing() {
		entity.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
	}

	private void melee(LivingEntity target, Vec3 aim, double dist) {
		int period = 13;
		if (mode == Mode.AXE) {
			// Switch to the axe to break a shield, back to the sword otherwise.
			boolean axe = target.isBlocking() && diff.ordinal() >= 1 || diff.ordinal() >= 2 && (age / 60) % 2 == 1;
			hold(kit.items[axe ? 1 : 0]);
			period = axe ? 21 : 13;
		} else if (healTicks <= 0) {
			hold(kit.items[0]);
		}
		double forward = dist > 2.8 ? 1 : dist < 1.8 ? -0.6 : 0.15;
		// W-tap: stronger bots step back right after a hit to control spacing.
		if (diff.ordinal() >= 2 && attackCooldown > period - 4) forward = -0.4;
		move(aim, forward, dist < 6 ? strafe() : 0, 1);

		boolean canBlock = entity.getOffhandItem().is(Util.item("shield")) && shieldDisabled <= 0;
		if (blockTicks > 0 && --blockTicks == 0) stopBlocking();
		if (canBlock && blockTicks <= 0 && dist < 4.5 && attackCooldown > 6 && entity.getRandom().nextDouble() < diff.block * 0.2) {
			blockTicks = 8 + entity.getRandom().nextInt(10);
			entity.startUsingItem(InteractionHand.OFF_HAND);
		}

		if (attackCooldown <= 0 && dist <= 3.2) {
			attackCooldown = period + diff.reaction / 2;
			stopBlocking();
			swing();
			if (entity.getRandom().nextDouble() < diff.aim) {
				boolean crit = entity.getRandom().nextDouble() < diff.crit;
				var damage = entity.getAttribute(Attributes.ATTACK_DAMAGE);
				if (crit) {
					entity.jumpFromGround();
					damage.setBaseValue(5);
				}
				entity.doHurtTarget(level, target);
				damage.setBaseValue(1);
			}
		}
	}

	private void stopBlocking() {
		if (blockTicks <= 0) return;
		blockTicks = 0;
		entity.stopUsingItem();
	}

	/** Golden apples in most modes, splash healing in potion mode. */
	private boolean heal(Vec3 aim, double dist) {
		if (mode == Mode.POT) {
			healTicks--;
			if (healsLeft > 0 && healTicks <= 0 && entity.getHealth() < 11) {
				healsLeft--;
				healTicks = 16 + diff.reaction;
				ItemStack pot = Util.potion("splash_potion", "strong_healing", 1);
				hold(pot);
				face(entity.position());
				ThrownSplashPotion thrown = new ThrownSplashPotion(level, entity, pot);
				thrown.setPos(entity.getX(), entity.getY() + 0.6, entity.getZ());
				thrown.setDeltaMovement(0, -0.6, 0);
				level.addFreshEntity(thrown);
				return true;
			}
			return false;
		}
		if (healTicks > 0) {
			move(aim, -0.8, strafe(), 0.4);
			if (--healTicks == 0) {
				entity.stopUsingItem();
				hold(kit.items[0]);
			}
			return true;
		}
		if (healsLeft > 0 && entity.getHealth() < 9 && (diff.ordinal() < 2 || dist > 3)) {
			healsLeft--;
			healTicks = 34;
			stopBlocking();
			hold(Util.stack("golden_apple", 1));
			// The game itself applies the apple's effects when the eating finishes.
			entity.startUsingItem(InteractionHand.MAIN_HAND);
			return true;
		}
		return false;
	}

	private void bow(LivingEntity target, Vec3 aim, double dist) {
		hold(kit.items[0]);
		double forward = dist > 24 ? 1 : dist < 10 ? -1 : 0;
		move(aim, forward, strafe(), drawTicks > 0 ? 0.6 : 1);
		if (drawTicks == 0) entity.startUsingItem(InteractionHand.MAIN_HAND);
		if (++drawTicks < 20 + diff.reaction) return;
		drawTicks = 0;
		entity.stopUsingItem();
		Arrow arrow = new Arrow(level, entity, Util.stack("arrow", 1), entity.getMainHandItem().copy());
		double flight = dist / 3.0;
		Vec3 point = aim.add(0, 1.1, 0);
		if (diff.ordinal() >= 2) point = point.add(target.getDeltaMovement().multiply(flight, 0, flight));
		Vec3 d = point.subtract(arrow.position());
		double drop = 0.5 * 0.05 * flight * flight;
		arrow.shoot(d.x, d.y + drop, d.z, 3.0f, (float) ((1 - diff.aim) * 12));
		level.addFreshEntity(arrow);
	}

	private void refillTotem() {
		if (mode != Mode.CRYSTAL) return;
		if (entity.getOffhandItem().isEmpty() && totemsLeft > 0 && ++totemTimer > diff.reaction * 2) {
			totemTimer = 0;
			totemsLeft--;
			entity.setItemSlot(EquipmentSlot.OFFHAND, Util.stack("totem_of_undying", 1));
		}
	}

	private void crystal(LivingEntity target, Vec3 aim, double dist) {
		if (dist > 9 && diff.ordinal() >= 1 && pearlCooldown <= 0) {
			// Simulated pearl: close the distance, with a cooldown and pearl damage.
			pearlCooldown = 80 + diff.reaction * 4;
			Vec3 away = entity.position().subtract(aim).multiply(1, 0, 1).normalize().scale(3.5);
			entity.teleportTo(aim.x + away.x, aim.y, aim.z + away.z);
			entity.hurtServer(level, level.damageSources().fall(), 2);
			return;
		}
		move(aim, dist > 4 ? 1 : dist < 2.5 ? -0.7 : 0, strafe(), 1);
		if (crystalTimer > 0) {
			crystalTimer--;
			return;
		}
		// Combat awareness: set off a crystal that is closer to the player than to the bot.
		if (diff.ordinal() >= 2 && (crystal == null || !crystal.isAlive())) {
			List<EndCrystal> near = level.getEntitiesOfClass(EndCrystal.class, entity.getBoundingBox().inflate(4));
			for (EndCrystal other : near) {
				if (target.distanceTo(other) < entity.distanceTo(other)) crystal = other;
			}
		}
		if (crystal != null && crystal.isAlive()) {
			face(crystal.position());
			if (entity.distanceTo(crystal) > 6) {
				crystal = null;
			} else if (entity.getRandom().nextDouble() < diff.aim) {
				hold(kit.items[0]);
				swing();
				crystal.hurtServer(level, level.damageSources().mobAttack(entity), 1);
				crystal = null;
				crystalTimer = diff.crystalDelay;
			}
			return;
		}
		BlockPos base = findBase(target);
		if (base != null) {
			boolean ready = level.getBlockState(base).is(Util.block("obsidian").getBlock())
					|| level.getBlockState(base).is(Util.block("bedrock").getBlock());
			face(Vec3.atCenterOf(base));
			swing();
			if (!ready) {
				hold(Util.stack("obsidian", 1));
				level.setBlock(base, Util.block("obsidian"), 3);
			} else {
				hold(Util.stack("end_crystal", 1));
				crystal = new EndCrystal(level, base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
				crystal.setShowBottom(false);
				level.addFreshEntity(crystal);
			}
			crystalTimer = diff.crystalDelay;
		} else if (dist <= 3.2 && attackCooldown <= 0) {
			attackCooldown = 13;
			hold(kit.items[0]);
			swing();
			if (entity.getRandom().nextDouble() < diff.aim) entity.doHurtTarget(level, target);
		}
	}

	/** A spot beside the target where a crystal fits and can be reached. */
	private BlockPos findBase(LivingEntity target) {
		BlockPos feet = target.blockPosition();
		BlockPos best = null;
		double bestScore = Double.MAX_VALUE;
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				for (int dy = -1; dy <= 0; dy++) {
					BlockPos p = feet.offset(dx, dy, dz);
					BlockPos above = p.above();
					if (level.getBlockState(p).isAir() || !level.getBlockState(above).isAir() || !level.getBlockState(above.above()).isAir()) continue;
					Vec3 top = Vec3.atBottomCenterOf(above);
					AABB space = new AABB(above).expandTowards(0, 1, 0);
					if (entity.getEyePosition().distanceTo(top) > 4.5 || target.getBoundingBox().intersects(space)
							|| entity.getBoundingBox().intersects(space)) continue;
					// Strong bots prefer spots that hurt the player more than themselves.
					double score = target.position().distanceTo(top) - (diff.ordinal() >= 2 ? entity.position().distanceTo(top) * 0.6 : 0);
					if (score < bestScore) {
						bestScore = score;
						best = p;
					}
				}
			}
		}
		return best;
	}
}
