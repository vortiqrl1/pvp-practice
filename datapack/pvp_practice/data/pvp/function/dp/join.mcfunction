tag @s add pvp.joined
scoreboard players add @s pvp.wins 0
scoreboard players add @s pvp.losses 0
function pvp:dp/lobby
tellraw @s {"text": "PvP Practice: open the book to start. Install the mod for smarter bots and the kit editor."}
