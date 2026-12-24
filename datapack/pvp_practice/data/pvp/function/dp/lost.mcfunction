scoreboard players set @s pvp.died 0
execute if entity @s[tag=pvp.match] run scoreboard players add @s pvp.losses 1
title @s title "Defeat"
function pvp:dp/lobby
