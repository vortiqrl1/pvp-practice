kill @e[tag=pvp.bot]
kill @e[tag=pvp.crystal]
kill @e[type=arrow]
kill @e[type=item]
execute if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 0 run function pvp:build/arena_crystal_0
execute if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 1 run function pvp:build/arena_crystal_1
execute if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 0 run function pvp:build/arena_sword_0
execute if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 1 run function pvp:build/arena_sword_1
execute if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 0 run function pvp:build/arena_axe_0
execute if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 1 run function pvp:build/arena_axe_1
execute if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 0 run function pvp:build/arena_pot_0
execute if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 1 run function pvp:build/arena_pot_1
execute if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 0 run function pvp:build/arena_bow_0
execute if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 1 run function pvp:build/arena_bow_1
