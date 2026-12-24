#!/usr/bin/env python3
"""Generates every command file.

pvp:setup/* and pvp:build/* (lobby and arenas) go into both the mod and the world data pack.
pvp:dp/* is the mod-free game and only goes into the data pack. Edit this file, not its output.
"""
import json, pathlib, shutil

ROOT = pathlib.Path(__file__).resolve().parent.parent
JAR = ROOT / 'src/main/resources/data/pvp'
DP = ROOT / 'datapack/pvp_practice'
MODES = ['crystal', 'sword', 'axe', 'pot', 'bow']
TITLES = dict(zip(MODES, ['Crystal PvP', 'Sword PvP', 'Axe PvP', 'Potion PvP', 'Bow PvP']))
MAPS = dict(zip(MODES, [('Obsidian Field', 'End Platform'), ('Classic Ring', 'Pillar Garden'),
                        ('Lumber Yard', 'Stone Court'), ('Sand Bowl', 'Nether Pit'), ('Long Range', 'Cover Maze')]))
DIFFS = ['Easy', 'Normal', 'Hard', 'Expert']
FLOOR, HEIGHT, PORTAL_Z = 64, 20, -18
STATIONS = [(-14, 8, 'enchanting_table', 'KIT EDITOR'), (14, 8, 'cartography_table', 'MAP SELECT'),
            (-14, -4, 'smithing_table', 'DIFFICULTY'), (14, -4, 'lodestone', 'STATISTICS'), (0, 16, 'lectern', 'INSTRUCTIONS')]

def cx(m): return 300 + MODES.index(m) * 128
def cz(i): return i * 128
def radius(m, i): return 30 if m == 'bow' else (18 if i == 0 else 24)
def portal_x(m): return -16 + MODES.index(m) * 8
def j(x): return json.dumps(x)

def fn(name, lines, shared=False):
    for base in [DP / 'data/pvp'] + ([JAR] if shared else []):
        p = base / 'function' / (name + '.mcfunction')
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text('\n'.join(lines) + '\n')

def fill(x1, y1, z1, x2, y2, z2, block):
    """One or more /fill commands, each within the 32768 block limit."""
    x1, x2, z1, z2 = min(x1, x2), max(x1, x2), min(z1, z2), max(z1, z2)
    step = max(1, 32768 // ((x2 - x1 + 1) * (z2 - z1 + 1)))
    return [f'fill {x1} {y} {z1} {x2} {min(y2, y + step - 1)} {z2} {block}' for y in range(y1, y2 + 1, step)]

def block(x, y, z, b): return f'setblock {x} {y} {z} {b}'

def sign(x, y, z, *lines):
    msgs = j((list(lines) + ['', '', '', ''])[:4])
    return block(x, y, z, f'oak_sign[rotation=0]{{front_text:{{messages:{msgs}}},back_text:{{messages:{msgs}}},is_waxed:1b}}')

# ---- arenas ----

def obstacles(m, i):
    """Boxes as (dx1, dx2, dz1, dz2, height), relative to the arena centre."""
    four = lambda a, b, c, d, h: [(sx * a, sx * b, sz * c, sz * d, h) for sx in (1, -1) for sz in (1, -1)]
    if m == 'crystal' and i == 1: return four(6, 7, 6, 7, 1)
    if m == 'sword' and i == 1: return four(9, 9, 9, 9, 4)
    if m == 'axe': return four(5, 5, 7, 10, 2) if i == 0 else four(10, 11, 10, 11, 3)
    if m == 'pot' and i == 1: return [(12, 12, -3, 3, 1), (-12, -12, -3, 3, 1), (-3, 3, 12, 12, 1), (-3, 3, -12, -12, 1)]
    if m == 'bow' and i == 0:
        return [(x, x, a, b, 2) for x in (7, -7) for a, b in ((3, 6), (-6, -3), (10, 12), (-12, -10), (20, 22), (-22, -20))]
    if m == 'bow':
        return [(s * x, s * x, t * a, t * b, 3) for s in (1, -1) for x in (4, 12, 20, 28)
                for t in (1, -1) for a, b in ((3, 5), (12, 14), (21, 23))]
    return []

def arena(m, i):
    x, z, r = cx(m), cz(i), radius(m, i)
    floor, under, trim = {
        'crystal': [('obsidian', 'obsidian', 'crying_obsidian'), ('end_stone', 'end_stone', 'crying_obsidian')],
        'sword': [('smooth_stone', 'stone', 'stone_bricks'), ('moss_block', 'stone', 'stone_bricks')],
        'axe': [('oak_planks', 'stone', 'stripped_oak_log'), ('polished_andesite', 'stone', 'stripped_oak_log')],
        'pot': [('smooth_sandstone', 'stone', 'cut_sandstone'), ('nether_bricks', 'stone', 'polished_blackstone')],
        'bow': [('grass_block', 'stone', 'mossy_stone_bricks')] * 2}[m][i]
    e = r + 1
    c = []
    c += fill(x - e, FLOOR - 4, z - e, x + e, FLOOR - 4, z + e, 'bedrock')
    c += fill(x - e, FLOOR - 3, z - e, x + e, FLOOR - 1, z + e, under)
    c += fill(x - e, FLOOR, z - e, x + e, FLOOR, z + e, trim)
    c += fill(x - r + 1, FLOOR, z - r + 1, x + r - 1, FLOOR, z + r - 1, floor)
    c += [block(x, FLOOR, z, 'sea_lantern')]
    c += fill(x + 8, FLOOR, z - 1, x + 8, FLOOR, z + 1, 'sea_lantern')
    c += fill(x - 8, FLOOR, z - 1, x - 8, FLOOR, z + 1, 'sea_lantern')
    c += fill(x - r, FLOOR + 1, z - r, x + r, FLOOR + HEIGHT - 1, z + r, 'air')
    for y1, y2, b in ((FLOOR + 1, FLOOR + 3, trim), (FLOOR + 4, FLOOR + HEIGHT, 'barrier')):
        for side in (-e, e):
            c += fill(x + side, y1, z - e, x + side, y2, z + e, b)
            c += fill(x - e, y1, z + side, x + e, y2, z + side, b)
    c += fill(x - r, FLOOR + HEIGHT, z - r, x + r, FLOOR + HEIGHT, z + r, 'barrier')
    for d in range(-e, e + 1, 6):
        c += [block(x + d, FLOOR + 3, z + s, 'sea_lantern') for s in (-e, e)]
        c += [block(x + s, FLOOR + 3, z + d, 'sea_lantern') for s in (-e, e)]
    for a, b, p, q, h in obstacles(m, i):
        c += fill(x + a, FLOOR + 1, z + p, x + b, FLOOR + h, z + q, trim)
    return c

# ---- lobby ----

def lobby():
    r = 22
    c = fill(-r, FLOOR - 1, -r, r, FLOOR - 1, r, 'stone')
    c += fill(-r, FLOOR, -r, r, FLOOR, r, 'polished_blackstone_bricks')
    c += fill(-r + 1, FLOOR, -r + 1, r - 1, FLOOR, r - 1, 'stone_bricks')
    c += fill(-r, FLOOR + 1, -r, r, FLOOR + 10, r, 'air')
    for s in (-12, 12):
        c += fill(-12, FLOOR, s, 12, FLOOR, s, 'chiseled_stone_bricks') + fill(s, FLOOR, -12, s, FLOOR, 12, 'chiseled_stone_bricks')
    c += fill(-r + 1, FLOOR, 0, r - 1, FLOOR, 0, 'polished_blackstone') + fill(0, FLOOR, -r + 1, 0, FLOOR, r - 1, 'polished_blackstone')
    for x in range(-3, 4):
        for z in range(-3, 4):
            c.append(block(x, FLOOR, z, 'polished_diorite' if (x + z) % 2 == 0 else 'polished_andesite'))
    c.append(block(0, FLOOR, 0, 'sea_lantern'))
    for x in (-20, -10, 10, 20):
        c += [block(x, FLOOR, z, 'sea_lantern') for z in (-20, -10, 10, 20)]
    for side in (-r, r):
        for y1, y2, b in ((1, 1, 'polished_blackstone_bricks'), (2, 4, 'glass')):
            c += fill(side, FLOOR + y1, -r, side, FLOOR + y2, r, b) + fill(-r, FLOOR + y1, side, r, FLOOR + y2, side, b)
        for d in range(-r + 2, r, 4):
            for x, z in ((side, d), (d, side)):
                c += fill(x, FLOOR + 1, z, x, FLOOR + 5, z, 'dark_oak_log') + [block(x, FLOOR + 6, z, 'sea_lantern')]
    for m in MODES:
        p = portal_x(m)
        c += fill(p - 2, FLOOR + 1, PORTAL_Z, p + 2, FLOOR + 5, PORTAL_Z, 'polished_blackstone_bricks')
        c += fill(p - 1, FLOOR + 1, PORTAL_Z, p + 1, FLOOR + 4, PORTAL_Z, 'air')
        c += fill(p - 1, FLOOR + 1, PORTAL_Z - 1, p + 1, FLOOR + 4, PORTAL_Z - 1, 'purple_stained_glass')
        c += fill(p - 2, FLOOR, PORTAL_Z, p + 2, FLOOR, PORTAL_Z, 'crying_obsidian')
        c.append(block(p, FLOOR + 5, PORTAL_Z, 'sea_lantern'))
        c.append(sign(p - 2, FLOOR + 1, PORTAL_Z + 1, TITLES[m], 'Walk through', 'the arch'))
    for x, z, b, label in STATIONS:
        c += fill(x - 1, FLOOR, z - 1, x + 1, FLOOR, z + 1, 'dark_oak_planks')
        c.append(block(x, FLOOR + 1, z, b))
        c.append(sign(x + 1, FLOOR + 1, z, label, 'Right-click', 'the block', '(needs mod)'))
    c.append(sign(-2, FLOOR + 1, -3, 'PVP PRACTICE', 'Portals: north', 'Guide: south', ''))
    c.append(sign(2, FLOOR + 1, -3, 'Use the book', 'or compass in', 'your hotbar', ''))
    return c

# ---- data pack game ----

ENCH = lambda **e: {'minecraft:enchantments': {'minecraft:' + k: v for k, v in e.items()}}

def kit(m):
    """(slot, item, count, components)"""
    tier = 'netherite' if m in ('crystal', 'pot') else 'diamond'
    k = []
    for slot, piece in zip(['armor.head', 'armor.chest', 'armor.legs', 'armor.feet'], ['helmet', 'chestplate', 'leggings', 'boots']):
        k.append((slot, f'{tier}_{piece}', 1, ENCH(**({'blast_protection': 4} if m == 'crystal' and piece == 'leggings' else {'protection': 4}))))
    sword = ('hotbar.0', f'{tier}_sword', 1, ENCH(sharpness=5))
    pot = lambda p: {'minecraft:potion_contents': {'potion': 'minecraft:' + p}}
    if m == 'sword': k += [sword, ('hotbar.1', 'golden_apple', 8, None), ('hotbar.8', 'cooked_beef', 64, None)]
    if m == 'axe':
        k += [sword, ('hotbar.1', 'diamond_axe', 1, ENCH(sharpness=5)), ('hotbar.2', 'bow', 1, None), ('hotbar.3', 'crossbow', 1, None),
              ('hotbar.4', 'golden_apple', 8, None), ('inventory.0', 'arrow', 16, None), ('weapon.offhand', 'shield', 1, None)]
    if m == 'pot':
        k += [sword, ('hotbar.1', 'golden_apple', 8, None), ('hotbar.2', 'potion', 1, pot('strong_strength')),
              ('hotbar.3', 'potion', 1, pot('strong_swiftness')), ('hotbar.8', 'cooked_beef', 64, None)]
        k += [(s, 'splash_potion', 1, pot('strong_healing')) for s in [f'hotbar.{n}' for n in range(4, 8)] + [f'inventory.{n}' for n in range(27)]]
    if m == 'bow':
        k += [('hotbar.0', 'bow', 1, ENCH(power=3, infinity=1)), ('hotbar.1', 'golden_apple', 4, None), ('inventory.0', 'arrow', 64, None)]
    if m == 'crystal':
        items = ['end_crystal', 'obsidian', 'golden_apple', 'ender_pearl', 'respawn_anchor', 'glowstone']
        k += [sword] + [(f'hotbar.{n + 1}', it, 16 if it == 'ender_pearl' else 64, None) for n, it in enumerate(items)]
        k += [('hotbar.7', 'netherite_pickaxe', 1, ENCH(efficiency=5)), ('hotbar.8', 'totem_of_undying', 1, None), ('weapon.offhand', 'totem_of_undying', 1, None)]
        k += [(f'inventory.{n}', 'totem_of_undying', 1, None) for n in range(9)]
    return k

def components(c):
    return '' if not c else '[' + ','.join(f'{key[10:]}={j(v)}' for key, v in c.items()) + ']'

def bot_summon(m):
    eq = {}
    names = {'armor.head': 'head', 'armor.chest': 'chest', 'armor.legs': 'legs', 'armor.feet': 'feet', 'hotbar.0': 'mainhand'}
    for slot, item, _, comp in kit(m):
        if slot in names:
            eq[names[slot]] = {'id': 'minecraft:' + item, 'count': 1, **({'components': comp} if comp else {})}
    if m in ('axe',): eq['offhand'] = {'id': 'minecraft:shield', 'count': 1}
    if m == 'crystal': eq['offhand'] = {'id': 'minecraft:totem_of_undying', 'count': 1}
    drops = ','.join(f'{s}:0.0f' for s in ['head', 'chest', 'legs', 'feet', 'mainhand', 'offhand'])
    mob = 'skeleton' if m == 'bow' else 'piglin_brute'
    extra = '' if m == 'bow' else 'IsImmuneToZombification:1b,'
    return (f'summon {mob} ~ ~ ~ {{Tags:["pvp.bot"],{extra}PersistenceRequired:1b,CanPickUpLoot:0b,Health:20f,'
            f'attributes:[{{id:"minecraft:max_health",base:20}},{{id:"minecraft:attack_damage",base:1}},{{id:"minecraft:follow_range",base:64}}],'
            f'equipment:{j(eq)},drop_chances:{{{drops}}}}}')

def click(text, value, color='dark_blue'):
    return {'text': text + '\n', 'color': color, 'click_event': {'action': 'run_command', 'command': f'trigger pvp set {value}'}}

def menu_book():
    plain = lambda t: {'text': t, 'color': 'black'}
    pages = [
        [plain('PVP PRACTICE\nClick to fight:\n\n')] + [click('> ' + TITLES[m], 11 + n) for n, m in enumerate(MODES)],
        [plain('Difficulty:\n')] + [click('> ' + d, 21 + n) for n, d in enumerate(DIFFS)] + [plain('\nMap:\n'), click('> First map', 31), click('> Second map', 32)],
        [click('> Rematch', 2), click('> Return to lobby', 1), click('> My statistics', 3), plain('\nYou can also walk through an arch in the lobby.')]]
    content = {'title': 'PvP Menu', 'author': 'PvP Practice', 'pages': [[{'text': ''}] + p for p in pages]}
    return f'give @s written_book[written_book_content={j(content)}]'

def say(text): return f'tellraw @s {j({"text": text})}'

def game():
    lob = ['scoreboard players set @s pvp.left 0', 'execute if entity @s[tag=pvp.match] run function pvp:dp/cleanup',
           'tag @s remove pvp.match', 'clear @s', 'effect clear @s', 'gamemode adventure @s', f'tp @s 0.5 {FLOOR + 1} 0.5 180 0',
           'effect give @s instant_health 1 10 true', 'effect give @s saturation 1 10 true', menu_book()]
    fn('dp/lobby', lob)
    fn('dp/load', ['scoreboard objectives add pvp.cfg dummy', 'scoreboard objectives add pvp trigger'] +
       [f'scoreboard objectives add pvp.{n} dummy' for n in ['diff', 'mode', 'map', 'wins', 'losses']] +
       ['scoreboard objectives add pvp.died deathCount', 'scoreboard objectives add pvp.left minecraft.custom:minecraft.leave_game',
        'scoreboard players set #mod pvp.cfg 0', 'scoreboard players set #boot pvp.cfg 60'])
    # The mod sets #mod to 1; the data pack then does nothing.
    fn('dp/tick', ['execute if score #boot pvp.cfg matches 1.. run scoreboard players remove #boot pvp.cfg 1',
                   'execute if score #boot pvp.cfg matches 0 unless score #mod pvp.cfg matches 1 run function pvp:dp/main'])
    main = ['execute unless score #built pvp.cfg matches 1 run function pvp:dp/first',
            'execute as @a[tag=!pvp.joined] run function pvp:dp/join',
            'execute as @e[type=player,scores={pvp.left=1..}] run function pvp:dp/lobby',
            'execute as @e[type=player,scores={pvp.died=1..}] run function pvp:dp/lost',
            'scoreboard players enable @a pvp', 'execute as @a[scores={pvp=1..}] run function pvp:dp/menu']
    for m in MODES:
        main.append(f'execute as @a[tag=!pvp.match,x={portal_x(m) - 1},y={FLOOR + 1},z={PORTAL_Z},dx=2,dy=2,dz=0] run function pvp:dp/enter/{m}')
    main.append('execute as @a[tag=pvp.match] run function pvp:dp/fight')
    fn('dp/main', main)
    fn('dp/first', ['function pvp:setup/rules', 'function pvp:setup/forceload', 'scoreboard players set #built pvp.cfg 1',
                    'schedule function pvp:build/all 5s'])
    fn('dp/join', ['tag @s add pvp.joined', 'scoreboard players add @s pvp.wins 0', 'scoreboard players add @s pvp.losses 0',
                   'function pvp:dp/lobby', say('PvP Practice: open the book to start. Install the mod for smarter bots and the kit editor.')])
    menu = ['execute if score @s pvp matches 1 run function pvp:dp/lobby', 'execute if score @s pvp matches 2 run function pvp:dp/start',
            'execute if score @s pvp matches 3 run function pvp:dp/stats']
    for n, m in enumerate(MODES):
        menu.append(f'execute if score @s pvp matches {11 + n} run function pvp:dp/enter/{m}')
        fn(f'dp/enter/{m}', [f'scoreboard players set @s pvp.mode {n + 1}', 'function pvp:dp/start'])
    for n, d in enumerate(DIFFS):
        menu += [f'execute if score @s pvp matches {21 + n} run scoreboard players set @s pvp.diff {n + 1}',
                 f'execute if score @s pvp matches {21 + n} run {say("Difficulty: " + d)}']
    for n in (0, 1):
        menu += [f'execute if score @s pvp matches {31 + n} run scoreboard players set @s pvp.map {n}',
                 f'execute if score @s pvp matches {31 + n} run {say(("First" if n == 0 else "Second") + " map selected")}']
    fn('dp/menu', menu + ['scoreboard players set @s pvp 0'])
    fn('dp/stats', ['tellraw @s ' + j(['Wins: ', {'score': {'name': '@s', 'objective': 'pvp.wins'}},
                                      '  Losses: ', {'score': {'name': '@s', 'objective': 'pvp.losses'}}])])
    start = ['execute unless score @s pvp.mode matches 1.. run scoreboard players set @s pvp.mode 2',
             'execute unless score @s pvp.diff matches 1.. run scoreboard players set @s pvp.diff 2',
             'execute unless score @s pvp.map matches 0.. run scoreboard players set @s pvp.map 0',
             'execute if entity @s[tag=pvp.match] run function pvp:dp/cleanup', 'tag @s add pvp.match'] + \
            [f'scoreboard players operation #{n} pvp.cfg = @s pvp.{n}' for n in ['mode', 'map', 'diff']] + \
            ['scoreboard players set #timer pvp.cfg 0', 'clear @s', 'effect clear @s', 'effect give @s instant_health 1 10 true',
             'effect give @s saturation 1 10 true', 'gamemode survival @s']
    cleanup = ['kill @e[tag=pvp.bot]', 'kill @e[tag=pvp.crystal]', 'kill @e[type=arrow]', 'kill @e[type=item]']
    fight = ['scoreboard players add #timer pvp.cfg 1', 'execute if score #timer pvp.cfg matches 1 run title @s actionbar "Get ready"']
    for n, m in enumerate(MODES):
        for i in (0, 1):
            cond = f'execute if score #mode pvp.cfg matches {n + 1} if score #map pvp.cfg matches {i} run'
            start.append(f'{cond} function pvp:dp/begin/{m}_{i}')
            cleanup.append(f'{cond} function pvp:build/arena_{m}_{i}')
            fight.append(f'execute if score #timer pvp.cfg matches 60 if score #mode pvp.cfg matches {n + 1} if score #map pvp.cfg matches {i} '
                         f'positioned {cx(m) + 6.5} {FLOOR + 1} {cz(i) + 0.5} run function pvp:dp/spawn/{m}')
            fn(f'dp/begin/{m}_{i}', [f'function pvp:build/arena_{m}_{i}', f'tp @s {cx(m) - 5.5} {FLOOR + 1} {cz(i) + 0.5} -90 0',
                                     f'function pvp:dp/kit/{m}', say(f'{TITLES[m]} on {MAPS[m][i]}')])
        fn(f'dp/kit/{m}', [f'item replace entity @s {slot} with {item}{components(c)} {count}' for slot, item, count, c in kit(m)])
        fn(f'dp/spawn/{m}', [bot_summon(m), 'function pvp:dp/bot/setup'])
    fn('dp/start', start)
    fn('dp/cleanup', cleanup)
    fight += ['execute if score #timer pvp.cfg matches 61 run title @s actionbar "FIGHT"',
              'execute if score #timer pvp.cfg matches 65.. unless entity @e[tag=pvp.bot] run function pvp:dp/won',
              'execute if score #timer pvp.cfg matches 65.. if entity @s[tag=pvp.match] run function pvp:dp/bot/tick']
    fn('dp/fight', fight)
    fn('dp/won', ['scoreboard players add @s pvp.wins 1', 'title @s title "Victory"', 'function pvp:dp/lobby'])
    fn('dp/lost', ['scoreboard players set @s pvp.died 0', 'execute if entity @s[tag=pvp.match] run scoreboard players add @s pvp.losses 1',
                   'title @s title "Defeat"', 'function pvp:dp/lobby'])
    setup = ['scoreboard players set #heals pvp.cfg 0', 'scoreboard players set #cd pvp.cfg 60']
    for d, (speed, knock, heals) in enumerate([(0.22, 0, 0), (0.28, 0, 2), (0.34, 0.2, 4), (0.4, 0.4, 6)], 1):
        cond = f'execute if score #diff pvp.cfg matches {d} run'
        setup += [f'{cond} attribute @e[tag=pvp.bot,limit=1] movement_speed base set {speed if d else 0}',
                  f'{cond} attribute @e[tag=pvp.bot,limit=1] knockback_resistance base set {knock}',
                  f'{cond} scoreboard players set #heals pvp.cfg {heals}']
    fn('dp/bot/setup', setup)
    tick = ['execute if score #cd pvp.cfg matches 1.. run scoreboard players remove #cd pvp.cfg 1',
            'execute if score #heal pvp.cfg matches 1.. run scoreboard players remove #heal pvp.cfg 1',
            'execute store result score #hp pvp.cfg run data get entity @e[tag=pvp.bot,limit=1] Health',
            'execute if score #hp pvp.cfg matches ..8 if score #heals pvp.cfg matches 1.. unless score #heal pvp.cfg matches 1.. run function pvp:dp/bot/heal',
            'execute if score #mode pvp.cfg matches 1 run function pvp:dp/bot/crystal']
    fn('dp/bot/tick', tick)
    # Skeletons are undead and cannot use these, so the bow bot does not heal.
    fn('dp/bot/heal', ['scoreboard players remove #heals pvp.cfg 1', 'scoreboard players set #heal pvp.cfg 100',
                       'execute if score #mode pvp.cfg matches 4 run effect give @e[tag=pvp.bot] instant_health 1 1',
                       'execute unless score #mode pvp.cfg matches 4..5 run effect give @e[tag=pvp.bot] regeneration 5 1',
                       'execute unless score #mode pvp.cfg matches 4..5 run effect give @e[tag=pvp.bot] absorption 120 0'])
    crystal = ['execute if score #cd pvp.cfg matches 0 at @s[distance=..64] if entity @e[tag=pvp.bot,distance=..6] '
               'positioned ~1.5 ~ ~ if block ~ ~ ~ air if block ~ ~1 ~ air run function pvp:dp/bot/place',
               'execute if score #cd pvp.cfg matches 5 run damage @e[tag=pvp.crystal,limit=1] 1']
    for d, delay in enumerate([60, 45, 30, 18], 1):
        crystal.append(f'execute if score #diff pvp.cfg matches {d} if score #cd pvp.cfg matches 0 run scoreboard players set #cd pvp.cfg {delay}')
    fn('dp/bot/crystal', crystal)
    fn('dp/bot/place', ['setblock ~ ~-1 ~ obsidian', 'summon end_crystal ~ ~ ~ {Tags:["pvp.crystal"],ShowBottom:0b}',
                        'scoreboard players set #cd pvp.cfg 14'])

def main():
    for d in (JAR / 'function', DP):
        shutil.rmtree(d, ignore_errors=True)
    rules = ['difficulty normal'] + ['gamerule ' + r for r in [
        'spawn_mobs false', 'advance_time false', 'advance_weather false', 'mob_griefing false', 'block_drops false',
        'mob_drops false', 'entity_drops false', 'show_advancement_messages false', 'immediate_respawn true',
        'keep_inventory true', 'send_command_feedback false', 'log_admin_commands false', 'max_block_modifications 32768',
        'respawn_radius 0']] + ['time set day', 'weather clear', f'setworldspawn 0 {FLOOR + 1} 0']
    fn('setup/rules', rules, True)
    load = ['forceload add -24 -24 24 24']
    everything = ['function pvp:build/lobby']
    fn('build/lobby', lobby(), True)
    for m in MODES:
        for i in (0, 1):
            fn(f'build/arena_{m}_{i}', arena(m, i), True)
            everything.append(f'function pvp:build/arena_{m}_{i}')
            e = radius(m, i) + 1
            load.append(f'forceload add {cx(m) - e} {cz(i) - e} {cx(m) + e} {cz(i) + e}')
    fn('setup/forceload', load, True)
    fn('build/all', everything, True)
    game()
    (DP / 'pack.mcmeta').write_text(j({'pack': {'description': 'PvP Practice: lobby, arenas and a mod-free game',
                                               'min_format': 129, 'max_format': 129},
                                  # No vanilla advancements, so no pop-ups during fights.
                                  'filter': {'block': [{'namespace': 'minecraft', 'path': 'advancement/.*'}]}}))
    tags = DP / 'data/minecraft/tags/function'
    tags.mkdir(parents=True)
    for name in ('load', 'tick'):
        (tags / f'{name}.json').write_text(j({'values': [f'pvp:dp/{name}']}))

main()
