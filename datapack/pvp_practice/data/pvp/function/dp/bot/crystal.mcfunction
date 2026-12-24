execute if score #cd pvp.cfg matches 0 at @s[distance=..64] if entity @e[tag=pvp.bot,distance=..6] positioned ~1.5 ~ ~ if block ~ ~ ~ air if block ~ ~1 ~ air run function pvp:dp/bot/place
execute if score #cd pvp.cfg matches 5 run damage @e[tag=pvp.crystal,limit=1] 1
execute if score #diff pvp.cfg matches 1 if score #cd pvp.cfg matches 0 run scoreboard players set #cd pvp.cfg 60
execute if score #diff pvp.cfg matches 2 if score #cd pvp.cfg matches 0 run scoreboard players set #cd pvp.cfg 45
execute if score #diff pvp.cfg matches 3 if score #cd pvp.cfg matches 0 run scoreboard players set #cd pvp.cfg 30
execute if score #diff pvp.cfg matches 4 if score #cd pvp.cfg matches 0 run scoreboard players set #cd pvp.cfg 18
