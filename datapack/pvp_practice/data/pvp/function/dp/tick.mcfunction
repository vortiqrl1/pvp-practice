execute if score #boot pvp.cfg matches 1.. run scoreboard players remove #boot pvp.cfg 1
execute if score #boot pvp.cfg matches 0 unless score #mod pvp.cfg matches 1 run function pvp:dp/main
