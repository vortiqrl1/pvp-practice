execute if score #cd pvp.cfg matches 1.. run scoreboard players remove #cd pvp.cfg 1
execute if score #heal pvp.cfg matches 1.. run scoreboard players remove #heal pvp.cfg 1
execute store result score #hp pvp.cfg run data get entity @e[tag=pvp.bot,limit=1] Health
execute if score #hp pvp.cfg matches ..8 if score #heals pvp.cfg matches 1.. unless score #heal pvp.cfg matches 1.. run function pvp:dp/bot/heal
execute if score #mode pvp.cfg matches 1 run function pvp:dp/bot/crystal
