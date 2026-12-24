execute if score @s pvp matches 1 run function pvp:dp/lobby
execute if score @s pvp matches 2 run function pvp:dp/start
execute if score @s pvp matches 3 run function pvp:dp/stats
execute if score @s pvp matches 11 run function pvp:dp/enter/crystal
execute if score @s pvp matches 12 run function pvp:dp/enter/sword
execute if score @s pvp matches 13 run function pvp:dp/enter/axe
execute if score @s pvp matches 14 run function pvp:dp/enter/pot
execute if score @s pvp matches 15 run function pvp:dp/enter/bow
execute if score @s pvp matches 21 run scoreboard players set @s pvp.diff 1
execute if score @s pvp matches 21 run tellraw @s {"text": "Difficulty: Easy"}
execute if score @s pvp matches 22 run scoreboard players set @s pvp.diff 2
execute if score @s pvp matches 22 run tellraw @s {"text": "Difficulty: Normal"}
execute if score @s pvp matches 23 run scoreboard players set @s pvp.diff 3
execute if score @s pvp matches 23 run tellraw @s {"text": "Difficulty: Hard"}
execute if score @s pvp matches 24 run scoreboard players set @s pvp.diff 4
execute if score @s pvp matches 24 run tellraw @s {"text": "Difficulty: Expert"}
execute if score @s pvp matches 31 run scoreboard players set @s pvp.map 0
execute if score @s pvp matches 31 run tellraw @s {"text": "First map selected"}
execute if score @s pvp matches 32 run scoreboard players set @s pvp.map 1
execute if score @s pvp matches 32 run tellraw @s {"text": "Second map selected"}
scoreboard players set @s pvp 0
