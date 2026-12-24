scoreboard players add #timer pvp.cfg 1
execute if score #timer pvp.cfg matches 1 run title @s actionbar "Get ready"
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 0 positioned 306.5 65 0.5 run function pvp:dp/spawn/crystal
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 1 positioned 306.5 65 128.5 run function pvp:dp/spawn/crystal
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 0 positioned 434.5 65 0.5 run function pvp:dp/spawn/sword
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 1 positioned 434.5 65 128.5 run function pvp:dp/spawn/sword
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 0 positioned 562.5 65 0.5 run function pvp:dp/spawn/axe
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 1 positioned 562.5 65 128.5 run function pvp:dp/spawn/axe
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 0 positioned 690.5 65 0.5 run function pvp:dp/spawn/pot
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 1 positioned 690.5 65 128.5 run function pvp:dp/spawn/pot
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 0 positioned 818.5 65 0.5 run function pvp:dp/spawn/bow
execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 1 positioned 818.5 65 128.5 run function pvp:dp/spawn/bow
execute if score #timer pvp.cfg matches 61 run title @s actionbar "FIGHT"
execute if score #timer pvp.cfg matches 65.. unless entity @e[tag=pvp.bot] run function pvp:dp/won
execute if score #timer pvp.cfg matches 65.. if entity @s[tag=pvp.match] run function pvp:dp/bot/tick
