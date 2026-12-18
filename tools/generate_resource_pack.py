#!/usr/bin/env python3
"""Generate the Relics & Rituals 1.21.11 Java resource pack."""
import json, math, os, struct, zlib, zipfile
from pathlib import Path

ROOT = Path("resource-pack")
COLORS = {
 "void": (160,35,255), "storm": (45,190,255), "blood": (225,30,55),
 "gravity": (245,175,35), "phantom": (180,155,255), "frost": (75,210,255),
 "ember": (255,95,20), "echo": (20,235,220), "aegis": (255,210,90),
 "nature": (90,220,45), "time": (255,190,55)
}
def write_png(path, rgb):
    w=h=16; raw=bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            edge=min(x,y,15-x,15-y)
            if (x in (7,8) or y in (7,8)) and 2<=x<=13 and 2<=y<=13: c=rgb
            elif (x+y)%7==0 and 2<=x<=13 and 2<=y<=13: c=tuple(min(255,int(v*.72+55)) for v in rgb)
            elif edge==1: c=tuple(int(v*.55) for v in rgb)
            else: c=(18+int(rgb[0]*.055),15+int(rgb[1]*.045),25+int(rgb[2]*.06))
            raw.extend(bytes(c))
    def chunk(tag,data): return struct.pack(">I",len(data))+tag+data+struct.pack(">I",zlib.crc32(tag+data)&0xffffffff)
    data=bytes([137,80,78,71,13,10,26,10])+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(bytes(raw),9))+chunk(b"IEND",b"")
    path.parent.mkdir(parents=True,exist_ok=True); path.write_bytes(data)

def cube(elements, a, b):
    faces={f:{"texture":"#all"} for f in ("down","up","north","south","west","east")}
    elements.append({"from":a,"to":b,"faces":faces})

def make_model(name):
    e=[]
    cube(e,[2,0,2],[14,2,14]); cube(e,[4,2,4],[12,3,12])
    cube(e,[6,5,6],[10,11,10]); cube(e,[7,11,7],[9,14,9])
    cube(e,[3,7,7],[6,12,9]); cube(e,[10,7,7],[13,12,9])
    cube(e,[7,7,3],[9,12,6]); cube(e,[7,7,10],[9,12,13])
    for i in range(8):
        a=i*math.pi/4; x=round(8+math.cos(a)*5.1); z=round(8+math.sin(a)*5.1); w=2 if i%2==0 else 1
        faces={f:{"texture":"#all"} for f in ("down","up","north","south","west","east")}
        e.append({"from":[x-w/2,8,z-.65],"to":[x+w/2,9,z+.65],
          "rotation":{"angle":22.5 if i%2==0 else -22.5,"axis":"y","origin":[8,8,8]},"faces":faces})
    if name in ("storm","frost","ember"): cube(e,[7,4,7],[9,5,9]); cube(e,[7,14,7],[9,15,9])
    if name in ("blood","void","phantom"): cube(e,[5,6,5],[11,7,11])
    if name in ("gravity","time","echo"): cube(e,[5,10,5],[11,11,11])
    if name in ("aegis","nature"): cube(e,[6,3,6],[10,4,10])
    return {"textures":{"all":f"relicsrituals:item/{name}","particle":f"relicsrituals:item/{name}"},
      "elements":e,"display":{
       "thirdperson_righthand":{"rotation":[0,90,0],"translation":[0,3,1],"scale":[.72,.72,.72]},
       "thirdperson_lefthand":{"rotation":[0,90,0],"translation":[0,3,1],"scale":[.72,.72,.72]},
       "firstperson_righthand":{"rotation":[0,-90,25],"translation":[1,3,1],"scale":[.78,.78,.78]},
       "firstperson_lefthand":{"rotation":[0,90,-25],"translation":[1,3,1],"scale":[.78,.78,.78]},
       "gui":{"rotation":[30,225,0],"translation":[0,0,0],"scale":[.9,.9,.9]},
       "ground":{"rotation":[0,0,0],"translation":[0,2,0],"scale":[.55,.55,.55]},
       "fixed":{"rotation":[0,0,0],"translation":[0,0,0],"scale":[.75,.75,.75]}}}

def main():
    ROOT.mkdir(exist_ok=True)
    (ROOT/"pack.mcmeta").write_text(json.dumps({"pack":{"pack_format":75,"description":"Relics & Rituals - 3D Relics (Minecraft 1.21.11)"}},indent=2))
    (ROOT/"README.md").write_text("# Relics & Rituals — 3D Resource Pack\\n\\nMinecraft Java 1.21.11 (pack format 75). Enable it in Options → Resource Packs. Keep the matching Paper plugin installed; it assigns the custom item model to each relic.\\n\\nThis first version includes 11 custom 3D item models and themed pixel textures. Dynamic R/Z cooldown HUD indicators are a separate plugin feature and are not included yet.\\n")
    for name,color in COLORS.items():
        item=ROOT/"assets/relicsrituals/items"/(name+".json"); item.parent.mkdir(parents=True,exist_ok=True)
        item.write_text(json.dumps({"model":{"type":"minecraft:model","model":f"relicsrituals:item/{name}"}},indent=2))
        model=ROOT/"assets/relicsrituals/models/item"/(name+".json"); model.parent.mkdir(parents=True,exist_ok=True)
        model.write_text(json.dumps(make_model(name),indent=2))
        write_png(ROOT/"assets/relicsrituals/textures/item"/(name+".png"),color)
    out=Path("RelicsRituals-3D-Pack.zip")
    with zipfile.ZipFile(out,"w",zipfile.ZIP_DEFLATED) as z:
        for p in ROOT.rglob("*"):
            if p.is_file(): z.write(p,p.relative_to(ROOT))
    print(f"Generated {out} with {len(COLORS)} relic models.")

if __name__=="__main__": main()
