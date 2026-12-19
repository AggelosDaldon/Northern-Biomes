"""Original 128x80 pixel-art skins for the Northern Biomes forest caribou."""
from pathlib import Path
from PIL import Image
import random, math
out=Path(__file__).resolve().parents[1]/'src/main/resources/assets/northern_biomes/textures/entity/reindeer'
out.mkdir(parents=True,exist_ok=True)
# Similar natural coat values; dark legs, pale throat, and rare lightly frosted coat.
palettes=[
    ('reindeer',(111,78,53),(193,177,150)),
    ('reindeer_gray',(113,94,76),(199,185,158)),
    ('reindeer_chestnut',(128,88,60),(203,183,153)),
    ('reindeer_dark',(89,69,55),(180,163,138)),
    ('reindeer_white',(157,143,122),(221,211,186)),
]
# UV islands match ModelPart cube texture layout exactly.
parts=[
 ('body',0,0,9,9,17),('shoulder',54,0,8,10,7),('neck',0,30,6,11,7),
 ('head',30,30,5,6,7),('muzzle',56,30,4,4,4),('ear',80,30,3,4,3),
 ('foreleg',0,54,3,6,3),('hindleg',15,54,4,7,5),('shin',36,54,2,5,2),
 ('hoof',46,54,3,2,3),('tail',60,54,3,4,3),('collar',74,54,6,2,7),
 ('antler',86,0,2,3,2),('antler',96,0,2,6,2),('antler',106,0,1,5,1),
 ('antler',112,0,1,4,1),('antler',118,0,1,4,1),('antler',86,12,1,5,1),
 ('antler',92,12,1,4,1),('antler',98,12,1,2,1)]
def blend(a,b,t):return tuple(round(x+(y-x)*max(0,min(1,t))) for x,y in zip(a,b))
def shade(a,v):return tuple(max(0,min(255,round(x+v))) for x in a)
def rectangles(u,v,w,h,d):
    return [('top',u+d,v,w,d),('bottom',u+d+w,v,w,d),
      ('west',u,v+d,d,h),('front',u+d,v+d,w,h),
      ('east',u+d+w,v+d,d,h),('back',u+d+w+d,v+d,w,h)]
for name,base,cream in palettes:
 for fawn in (False,True):
    im=Image.new('RGBA',(128,80),(0,0,0,0));rng=random.Random(3017)
    for part,u,v,w,h,d in parts:
     for face,fx,fy,fw,fh in rectangles(u,v,w,h,d):
      patch={}
      for y in range(fh):
       for x in range(fw):
        t=y/max(1,fh-1);s=x/max(1,fw-1)
        n=patch.setdefault((x//2,y//2),rng.choice((-8,-4,0,3,7)))+rng.choice((-3,-1,0,1,3))
        c=base
        if part=='body':
            # Weathered, layered fur; a creamy lower belly and deep dorsal stripe.
            c=blend(base,cream,max(0,(t-.73)*1.8) if face in ('east','west') else .68 if face=='bottom' else 0)
            if face=='top': c=shade(c,-9 if 0.3<s<0.7 else -3)
            if fawn and face in ('east','west') and y in (1,3,5) and (x+2*y)%4==0:c=blend(c,cream,.86)
        elif part=='shoulder':
            c=blend(base,cream,.72 if face=='front' else .23+.35*t if face in ('east','west') else .05)
        elif part=='neck':
            # Cream throat against a darker mane, with irregular boundary pixels.
            if face=='front': c=blend(base,cream,.83)
            elif face in ('west','east'):
                frontness=(1-s) if face=='west' else s
                c=blend(base,cream,max(0,(frontness-.30)*1.30 + .16*t))
            elif face=='back': c=shade(base,-12)
        elif part=='head':
            c=blend(base,cream, .45 if y>=fh-2 and face in ('east','west','front') else .03)
            if face=='top': c=shade(c,-9)
        elif part=='muzzle':
            c=blend(base,cream,.72)
            if face=='front' and y<2: c=(49,43,39)
            if face=='top': c=blend(c,(64,52,43),.48)
            if face in ('east','west') and y<2 and ((face=='west' and x==0) or (face=='east' and x==fw-1)):c=(61,49,42)
        elif part=='ear':
            c=blend(base,cream,.48 if face=='front' and 0<x<fw-1 and y<3 else .06)
        elif part in ('foreleg','hindleg'):
            c=blend(base,(60,48,41),.20+.40*t)
        elif part=='shin': c=blend(base,(52,43,37),.62+.20*t)
        elif part=='hoof': c=(48,43,39)
        elif part=='tail': c=blend(base,cream,.82 if face=='front' or face=='bottom' else .11)
        elif part=='collar':c=(112,44,37) if y%2==0 else (133,54,43)
        elif part=='antler': c=blend((115,88,59),(201,178,132),.68-.24*t)
        if face=='bottom':n-=6
        if face=='top':n+=4
        im.putpixel((fx+x,fy+y),(*shade(c,n),255))
      if part=='head' and face in ('west','east'):
       # One dark eye per side, with a tiny catchlight on the brow side.
       ix=2 if face=='west' else fw-3
       for dx,dy,col in [(0,0,(34,28,25)),(1,0,(43,35,30)),(0,1,(50,39,31)),(1,1,(168,146,119))]:
        if ix+dx<fw:im.putpixel((fx+ix+dx,fy+1+dy),(*col,255))
    if fawn:filename=name+'_fawn.png'
    else:filename=name+'.png'
    im.save(out/filename,optimize=True)
