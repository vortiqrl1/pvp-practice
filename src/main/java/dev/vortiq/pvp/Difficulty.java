package dev.vortiq.pvp;

/** Every number that separates a weak bot from a strong one. */
public enum Difficulty {
	//      react aim   speed  strafe block heals crit  crystal totems
	EASY(   12,   0.50, 0.15,  0.0,   0.00, 0,    0.00, 30,     0),
	NORMAL( 8,    0.70, 0.21,  0.5,   0.25, 2,    0.10, 18,     1),
	HARD(   5,    0.85, 0.26,  0.8,   0.50, 4,    0.40, 9,      3),
	EXPERT( 2,    0.96, 0.285, 1.0,   0.75, 6,    0.70, 3,      6);

	public final int reaction;
	public final double aim, speed, strafe, block;
	public final int heals;
	public final double crit;
	public final int crystalDelay, totems;

	Difficulty(int reaction, double aim, double speed, double strafe, double block, int heals, double crit, int crystalDelay, int totems) {
		this.reaction = reaction;
		this.aim = aim;
		this.speed = speed;
		this.strafe = strafe;
		this.block = block;
		this.heals = heals;
		this.crit = crit;
		this.crystalDelay = crystalDelay;
		this.totems = totems;
	}

	public String title() {
		return name().charAt(0) + name().substring(1).toLowerCase(java.util.Locale.ROOT);
	}
}
