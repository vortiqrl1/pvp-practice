execute unless score #built pvp.cfg matches 1 run function pvp:dp/first
execute as @a[tag=!pvp.joined] run function pvp:dp/join
execute as @e[type=player,scores={pvp.left=1..}] run function pvp:dp/lobby
execute as @e[type=player,scores={pvp.died=1..}] run function pvp:dp/lost
scoreboard players enable @a pvp
execute as @a[scores={pvp=1..}] run function pvp:dp/menu
execute as @a[tag=!pvp.match,x=-17,y=65,z=-18,dx=2,dy=2,dz=0] run function pvp:dp/enter/crystal
execute as @a[tag=!pvp.match,x=-9,y=65,z=-18,dx=2,dy=2,dz=0] run function pvp:dp/enter/sword
execute as @a[tag=!pvp.match,x=-1,y=65,z=-18,dx=2,dy=2,dz=0] run function pvp:dp/enter/axe
execute as @a[tag=!pvp.match,x=7,y=65,z=-18,dx=2,dy=2,dz=0] run function pvp:dp/enter/pot
execute as @a[tag=!pvp.match,x=15,y=65,z=-18,dx=2,dy=2,dz=0] run function pvp:dp/enter/bow
execute as @a[tag=pvp.match] run function pvp:dp/fight
