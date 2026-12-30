import math
import re
BASE=["gamerule send_command_feedback false","gamerule advance_time false","gamerule advance_weather false","gamerule spawn_mobs false","time set noon","weather clear","difficulty normal","kill @e[type=!player]","gamemode creative @a","setblock 0 109 0 barrier","tp @a 0.5 110 0.5",'scoreboard objectives add side dummy {text:"Practice",color:gold,bold:true}',"scoreboard objectives setdisplay sidebar side"]+[f"scoreboard players set Line_{i} side {i}" for i in range(15)]
PVP=["fill -20 199 -20 20 199 20 minecraft:stone","tp @a 0.5 200 0.5"]+[f"effect give @a {e} infinite 1" for e in("speed","strength","regeneration","fire_resistance")]
for i in range(60):
    a=i*math.pi/30; r=5+i%4*3
    PVP.append(f"summon husk {math.cos(a)*r:.2f} 200 {math.sin(a)*r:.2f} "+'{NoAI:1b,Silent:1b,PersistenceRequired:1b,equipment:{head:{id:"minecraft:diamond_helmet",components:{"minecraft:enchantments":{"minecraft:protection":4}}},chest:{id:"minecraft:diamond_chestplate",components:{"minecraft:enchantments":{"minecraft:protection":4}}},legs:{id:"minecraft:diamond_leggings"},feet:{id:"minecraft:diamond_boots"},mainhand:{id:"minecraft:diamond_sword"}}}')
CHESTS=[]
for i in range(-18,19,2): CHESTS+=[f"setblock {i} 200 18 chest",f"setblock {i} 200 -18 chest",f"setblock 18 200 {i} oak_sign",f"setblock -18 200 {i} ender_chest"]
SKINS=["steve","alex","ari","efe","kai","makena","noor","sunny","zuri"]
def players(GEAR):
  PLAYERS=[c+" true" if c.startswith("effect") else c for c in PVP[:6]]
  for n in range(60):
      i=n*7%60; a=i*math.pi/30; r=5+i%4*3; model="slim" if n%2 else "wide"; metal="netherite" if n%3 else "diamond"
      item={0:"diamond_sword",1:"netherite_axe",2:"bow"}[n%3] if n%6 else "mace"
      trim=',"minecraft:trim":{pattern:"minecraft:sentry",material:"minecraft:gold"}' if GEAR and n%4==1 else ""
      chest="minecraft:elytra" if GEAR and n%8==2 else f"minecraft:{metal}_chestplate"; head="minecraft:player_head" if GEAR and n%8==6 else f"minecraft:{metal}_helmet"
      worn=",".join(f'{slot}:{{id:"{id}",components:{{"minecraft:enchantments":{{"minecraft:protection":4}}{trim if metal in id else ""}}}}}' for slot,id in(("head",head),("chest",chest),("legs",f"minecraft:{metal}_leggings"),("feet",f"minecraft:{metal}_boots")))
      if GEAR and n%4==3: worn+=',offhand:{id:"minecraft:shield",components:{"minecraft:enchantments":{"minecraft:unbreaking":3}}}'
      PLAYERS.append(f"summon mannequin {math.cos(a)*r:.2f} 200 {math.sin(a)*r:.2f} "+f'{{Silent:1b,immovable:1b,hide_description:1b,CustomName:"Player_{n:02}",CustomNameVisible:1b,Rotation:[{n*37%360}f,{n*13%40-20}f],profile:{{texture:"minecraft:entity/player/{model}/{SKINS[n%9]}",model:"{model}"}},equipment:{{{worn},mainhand:{{id:"minecraft:{item}",components:{{"minecraft:enchantments":{{"minecraft:unbreaking":3}}}}}}}}}}')
  return PLAYERS+[c for c in CHESTS if "ender" not in c]
PLAYERS=players(False); GEARED=players(True)


NAMES = ["Notch", "jeb_", "Dinnerbone", "Grumm", "MojangSupport", "Marc_IRL", "Searge", "slicedlime"]


def downloaded():
    commands, player = [], 0
    for command in GEARED:
        if command.startswith("summon mannequin"):
            command = re.sub(r"profile:\{[^}]*\}", f'profile:{{name:"{NAMES[player % len(NAMES)]}"}}', command)
            if player % 2 == 0:
                command = re.sub(r"equipment:.*", "equipment:{}}", command)
            player += 1
        commands.append(command)
    return commands


def states():
    looks = ["", 'Glowing:1b,', 'HasVisualFire:1b,', 'active_effects:[{id:"minecraft:invisibility",duration:-1,show_particles:0b}],',
             'pose:"crouching",', 'pose:"swimming",', 'pose:"fall_flying",', 'pose:"sleeping",']
    commands, player = [], 0
    for command in GEARED:
        if command.startswith("summon mannequin"):
            extra = looks[player % len(looks)] + ('Tags:["hurt"],' if player % 3 == 0 else "")
            command = command.replace("{Silent", "{" + extra + "Silent", 1)
            if player % 2 == 0:
                command = command.replace("profile:{", 'profile:{cape:"minecraft:entity/equipment/wings/elytra",', 1)
            player += 1
        commands.append(command)
    return commands


STATES = states()
DOWNLOADED = downloaded()
PVP+=CHESTS
