scoreboard players set #heals pvp.cfg 0
scoreboard players set #cd pvp.cfg 60
execute if score #diff pvp.cfg matches 1 run attribute @e[tag=pvp.bot,limit=1] movement_speed base set 0.22
execute if score #diff pvp.cfg matches 1 run attribute @e[tag=pvp.bot,limit=1] knockback_resistance base set 0
execute if score #diff pvp.cfg matches 1 run scoreboard players set #heals pvp.cfg 0
execute if score #diff pvp.cfg matches 2 run attribute @e[tag=pvp.bot,limit=1] movement_speed base set 0.28
execute if score #diff pvp.cfg matches 2 run attribute @e[tag=pvp.bot,limit=1] knockback_resistance base set 0
execute if score #diff pvp.cfg matches 2 run scoreboard players set #heals pvp.cfg 2
execute if score #diff pvp.cfg matches 3 run attribute @e[tag=pvp.bot,limit=1] movement_speed base set 0.34
execute if score #diff pvp.cfg matches 3 run attribute @e[tag=pvp.bot,limit=1] knockback_resistance base set 0.2
execute if score #diff pvp.cfg matches 3 run scoreboard players set #heals pvp.cfg 4
execute if score #diff pvp.cfg matches 4 run attribute @e[tag=pvp.bot,limit=1] movement_speed base set 0.4
execute if score #diff pvp.cfg matches 4 run attribute @e[tag=pvp.bot,limit=1] knockback_resistance base set 0.4
execute if score #diff pvp.cfg matches 4 run scoreboard players set #heals pvp.cfg 6
