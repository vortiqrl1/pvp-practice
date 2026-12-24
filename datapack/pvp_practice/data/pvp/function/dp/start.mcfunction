execute unless score @s pvp.mode matches 1.. run scoreboard players set @s pvp.mode 2
execute unless score @s pvp.diff matches 1.. run scoreboard players set @s pvp.diff 2
execute unless score @s pvp.map matches 0.. run scoreboard players set @s pvp.map 0
execute if entity @s[tag=pvp.match] run function pvp:dp/cleanup
tag @s add pvp.match
scoreboard players operation #mode pvp.cfg = @s pvp.mode
scoreboard players operation #map pvp.cfg = @s pvp.map
scoreboard players operation #diff pvp.cfg = @s pvp.diff
scoreboard players set #timer pvp.cfg 0
clear @s
effect clear @s
effect give @s instant_health 1 10 true
effect give @s saturation 1 10 true
gamemode survival @s
execute if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 0 run function pvp:dp/begin/crystal_0
execute if score #mode pvp.cfg matches 1 if score #map pvp.cfg matches 1 run function pvp:dp/begin/crystal_1
execute if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 0 run function pvp:dp/begin/sword_0
execute if score #mode pvp.cfg matches 2 if score #map pvp.cfg matches 1 run function pvp:dp/begin/sword_1
execute if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 0 run function pvp:dp/begin/axe_0
execute if score #mode pvp.cfg matches 3 if score #map pvp.cfg matches 1 run function pvp:dp/begin/axe_1
execute if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 0 run function pvp:dp/begin/pot_0
execute if score #mode pvp.cfg matches 4 if score #map pvp.cfg matches 1 run function pvp:dp/begin/pot_1
execute if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 0 run function pvp:dp/begin/bow_0
execute if score #mode pvp.cfg matches 5 if score #map pvp.cfg matches 1 run function pvp:dp/begin/bow_1
