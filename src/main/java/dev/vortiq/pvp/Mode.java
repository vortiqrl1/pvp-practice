package dev.vortiq.pvp;

public enum Mode {
	CRYSTAL("Crystal PvP", "end_crystal", "Obsidian Field", "End Platform"),
	SWORD("Sword PvP", "diamond_sword", "Classic Ring", "Pillar Garden"),
	AXE("Axe PvP", "diamond_axe", "Lumber Yard", "Stone Court"),
	POT("Potion PvP", "splash_potion", "Sand Bowl", "Nether Pit"),
	BOW("Bow PvP", "bow", "Long Range", "Cover Maze");

	public final String title;
	public final String icon;
	public final String[] maps;

	Mode(String title, String icon, String first, String second) {
		this.title = title;
		this.icon = icon;
		this.maps = new String[]{first, second};
	}

	public String id() {
		return name().toLowerCase(java.util.Locale.ROOT);
	}
}
