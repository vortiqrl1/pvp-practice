scoreboard players remove #heals pvp.cfg 1
scoreboard players set #heal pvp.cfg 100
execute if score #mode pvp.cfg matches 4 run effect give @e[tag=pvp.bot] instant_health 1 1
execute unless score #mode pvp.cfg matches 4..5 run effect give @e[tag=pvp.bot] regeneration 5 1
execute unless score #mode pvp.cfg matches 4..5 run effect give @e[tag=pvp.bot] absorption 120 0
