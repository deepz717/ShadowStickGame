"""Generate the original, landscape ShadowStick arena paintings with Pillow.

The artwork is built from layered vector shapes and procedural atmosphere; no
external game art or downloaded assets are used. Run from the repository root.
"""

from __future__ import annotations

import math
import random
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter


ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "assets" / "backgrounds" / "arenas"
W, H = 1600, 900

SCENES = [
    ("samurai_dojo.jpg", "dojo", (20, 34, 50), (224, 136, 89), (38, 56, 63), (25, 34, 36)),
    ("cyberpunk_neon_city.jpg", "city", (7, 13, 39), (122, 45, 132), (26, 41, 81), (11, 20, 40)),
    ("ancient_temple_ruins.jpg", "temple", (43, 61, 71), (202, 173, 118), (72, 79, 66), (32, 43, 40)),
    ("volcanic_battlefield.jpg", "volcano", (35, 24, 36), (247, 92, 35), (72, 39, 35), (26, 28, 32)),
    ("snowy_mountain.jpg", "snow", (57, 101, 141), (218, 236, 245), (107, 142, 158), (39, 58, 75)),
    ("desert_warrior.jpg", "desert", (120, 81, 62), (246, 188, 112), (145, 102, 68), (67, 49, 41)),
    ("haunted_forest.jpg", "forest", (13, 29, 38), (115, 151, 164), (31, 55, 58), (12, 24, 29)),
    ("sky_fortress.jpg", "sky", (68, 128, 173), (246, 206, 156), (110, 145, 153), (39, 67, 82)),
    ("industrial_factory.jpg", "factory", (30, 42, 51), (211, 132, 75), (65, 78, 80), (24, 31, 34)),
    ("mystic_realm.jpg", "mystic", (28, 27, 76), (116, 103, 207), (67, 65, 117), (24, 27, 53)),
]


def mix(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def polygon(draw, points, color, outline=None, width=1):
    draw.polygon(points, fill=color)
    if outline:
        draw.line(points + [points[0]], fill=outline, width=width, joint="curve")


def line(draw, points, fill, width=2):
    draw.line(points, fill=fill, width=width, joint="curve")


def glow_layer(scene, horizon):
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    cx, cy = W * (0.52 if scene != "city" else 0.76), horizon * 0.54
    for r in range(440, 0, -8):
        alpha = round(1.8 * (1 - r / 440) ** 2)
        d.ellipse((cx-r, cy-r, cx+r, cy+r), fill=(255, 198, 130, alpha))
    return layer.filter(ImageFilter.GaussianBlur(12))


def base_sky(top, sun, scene, rng):
    horizon = 570
    im = Image.new("RGB", (W, H))
    p = im.load()
    for y in range(H):
        t = min(1.0, y / horizon)
        c = mix(top, sun, t * 0.78)
        for x in range(W):
            p[x, y] = c
    im = Image.alpha_composite(im.convert("RGBA"), glow_layer(scene, horizon))
    d = ImageDraw.Draw(im, "RGBA")
    if scene in ("city", "forest", "mystic"):
        for _ in range(150):
            x, y = rng.randrange(W), rng.randrange(20, 510)
            size = rng.choice((1, 2, 2, 3))
            col = (179, 213, 255, rng.randrange(35, 145)) if scene != "city" else (95, 226, 255, rng.randrange(25, 110))
            d.ellipse((x, y, x+size, y+size), fill=col)
    elif scene in ("snow", "sky"):
        for _ in range(42):
            x, y, r = rng.randrange(W), rng.randrange(50, 540), rng.randrange(14, 60)
            d.ellipse((x-r*2, y-r, x+r*2, y+r), fill=(231, 246, 255, rng.randrange(7, 24)))
    elif scene == "volcano":
        for _ in range(50):
            x, y, r = rng.randrange(W), rng.randrange(120, 620), rng.randrange(2, 7)
            d.ellipse((x-r, y-r, x+r, y+r), fill=(255, 125, 48, rng.randrange(35, 100)))
    return im, horizon


def ridge(draw, y, color, rng, amplitude=90):
    pts = [(0, y + rng.randrange(-15, 20))]
    x = 0
    while x < W:
        x += rng.randrange(90, 210)
        pts.append((min(x, W), y - rng.randrange(8, amplitude)))
        pts.append((min(x + rng.randrange(45, 120), W), y + rng.randrange(-5, 45)))
    pts.extend([(W, H), (0, H)])
    polygon(draw, pts, color)


def architecture(draw, kind, palette, rng):
    ink, mid, light, accent = palette
    # The scenic structures frame the upper field and keep the play strip readable.
    if kind == "dojo":
        for side in (0, 1):
            x = 80 if side == 0 else 1290
            draw.rectangle((x, 285, x+230, 592), fill=(*ink, 255))
            for yy in (330, 410, 490):
                draw.rectangle((x-20, yy, x+250, yy+16), fill=(*mid, 235))
                polygon(draw, [(x-54, yy+3), (x+112, yy-72), (x+284, yy+3)], (*ink, 255), (*light, 190), 3)
            for wx in range(x+24, x+215, 52):
                draw.rectangle((wx, 375, wx+19, 485), fill=(*accent, 145))
        # Torii gates sit at the far sides.
        for x in (35, 1375):
            draw.rectangle((x, 350, x+24, 622), fill=(*accent, 255))
            draw.rectangle((x-50, 328, x+76, 353), fill=(*accent, 255))
            draw.rectangle((x-37, 365, x+62, 380), fill=(*mid, 255))
    elif kind == "city":
        for side in (0, 1):
            start = 0 if side == 0 else 1120
            for i in range(5):
                x = start + i * 108
                h = rng.randrange(240, 450)
                y = 610-h
                draw.rectangle((x, y, x+95, 610), fill=(*ink, 255))
                draw.rectangle((x+8, y+8, x+87, y+18), fill=(*accent, 95))
                for wy in range(y+40, 585, 38):
                    for wx in range(x+12, x+86, 24):
                        c = (*light, rng.randrange(75, 180)) if rng.random() < .58 else (*accent, 80)
                        draw.rectangle((wx, wy, wx+9, wy+17), fill=c)
                line(draw, [(x, y), (x+48, y-28), (x+95, y)], (*light, 110), 3)
        line(draw, [(805, 320), (805, 578)], (*accent, 125), 5)
    elif kind == "temple":
        for x in (60, 1290):
            draw.rectangle((x, 370, x+250, 613), fill=(*ink, 255))
            for col in range(3):
                cx = x + 28 + col*78
                draw.rectangle((cx, 400, cx+25, 600), fill=(*light, 210))
                draw.ellipse((cx-6, 387, cx+31, 405), fill=(*accent, 240))
            polygon(draw, [(x-35, 380), (x+125, 285), (x+285, 380)], (*mid, 255), (*light, 190), 4)
            for k in range(5):
                line(draw, [(x+30+k*42, 505), (x+75+k*35, 580)], (*accent, 55), 3)
    elif kind == "volcano":
        polygon(draw, [(250, 600), (495, 280), (635, 405), (805, 172), (1032, 600)], (*ink, 255), (*mid, 220), 2)
        polygon(draw, [(690, 330), (805, 172), (945, 420), (850, 385), (815, 420)], (*accent, 255))
        for pts in [[(795,240),(775,345),(820,390),(790,450),(835,510)],[(870,285),(900,365),(865,420),(925,495)]]:
            line(draw, pts, (255, 116, 37, 245), 12)
            line(draw, pts, (255, 204, 89, 180), 4)
        for x in (0, 1360):
            polygon(draw, [(x, 420), (x+95, 355), (x+170, 600), (x, 625)], (*mid, 255))
    elif kind == "snow":
        ridge(draw, 520, (*mid, 255), rng, 260)
        for x in range(-60, W+100, 290):
            peak = rng.randrange(250, 405)
            polygon(draw, [(x, 580), (x+140, peak), (x+300, 580)], (*light, 245))
            polygon(draw, [(x+140, peak), (x+202, peak+130), (x+160, peak+105), (x+125, peak+145)], (83, 128, 161, 230))
            polygon(draw, [(x+108, peak+78), (x+140, peak), (x+172, peak+80), (x+147, peak+63), (x+135, peak+100)], (246, 252, 255, 240))
        for side in (0,1):
            x = 30 if side == 0 else 1450
            for i in range(4):
                tx=x+i*38
                polygon(draw,[(tx,590),(tx+36,420-i*18),(tx+72,590)],(25,66,83,240))
                polygon(draw,[(tx+18,500),(tx+36,445-i*18),(tx+54,500)],(186,225,237,225))
    elif kind == "desert":
        for side in (0,1):
            x=0 if side==0 else 1240
            for i in range(4):
                px=x+i*70
                draw.rectangle((px,390,px+95,615),fill=(*ink,255))
                draw.rectangle((px+22,445,px+68,612),fill=(31,28,34,235))
                draw.rectangle((px-12,380,px+108,402),fill=(*light,230))
            polygon(draw,[(x-70,390),(x+180,290),(x+440,390)],(*mid,255))
        draw.ellipse((660,135,900,375),fill=(255,220,152,160))
        draw.ellipse((700,175,860,335),fill=(255,239,193,210))
    elif kind == "forest":
        for side in (0,1):
            x=30 if side==0 else 1390
            for i in range(5):
                tx=x+i*44
                drift=rng.randrange(-85,85)
                line(draw,[(tx,640),(tx+drift,470),(tx+drift-28,330)],(*ink,255),rng.randrange(17,32))
                line(draw,[(tx+drift-10,470),(tx+drift+70,420),(tx+drift+110,330)],(*ink,255),14)
                line(draw,[(tx+drift-20,520),(tx+drift-95,460),(tx+drift-125,392)],(*ink,255),12)
        draw.ellipse((650,105,930,385),fill=(195,220,227,210))
        draw.ellipse((686,141,894,349),fill=(230,238,236,190))
        for y in range(410,590,52):
            draw.rectangle((0,y,W,y+22),fill=(174,205,209,16))
    elif kind == "sky":
        # Floating rock shelves and a distant citadel.
        for x,y,s in [(85,345,1.0),(1180,295,1.15),(560,250,.66)]:
            polygon(draw,[(x,y),(x+180*s,y-50*s),(x+360*s,y),(x+290*s,y+42*s),(x+95*s,y+35*s)],(*light,220))
            polygon(draw,[(x+40*s,y+22*s),(x+310*s,y+20*s),(x+250*s,y+128*s),(x+145*s,y+168*s)],(*ink,240))
            line(draw,[(x+118*s,y+50*s),(x+164*s,y+120*s),(x+190*s,y+125*s)],(*accent,220),4)
        draw.rectangle((640,330,960,510),fill=(*ink,240))
        for x in range(650,970,80):
            draw.rectangle((x,280,x+24,370),fill=(*mid,240))
            polygon(draw,[(x-13,285),(x+12,235),(x+38,285)],(*accent,220))
    elif kind == "factory":
        for x in (30,1320):
            for i in range(3):
                xx=x+i*92
                draw.rectangle((xx,365,xx+70,610),fill=(*ink,255))
                draw.rectangle((xx+14,400,xx+57,610),fill=(25,33,38,255))
                line(draw,[(xx+10,400),(xx+60,400)],(*accent,220),6)
            draw.rectangle((x+5,345,x+65,380),fill=(*mid,255))
            line(draw,[(x-20,350),(x+260,350)],(*light,150),8)
            for j in range(5):
                line(draw,[(x+j*54,355),(x+j*54+70,600)],(*mid,170),5)
        for y in (455,520):
            line(draw,[(0,y),(W,y)],(*light,95),7)
            for x in range(0,W,150): draw.ellipse((x,y-9,x+18,y+9),fill=(*accent,175))
    elif kind == "mystic":
        # Ringed portal and floating monoliths frame the open center.
        for r,alpha,wid in [(190,48,24),(145,70,12),(104,100,7)]:
            draw.ellipse((800-r,390-r,800+r,390+r),outline=(*accent,alpha),width=wid)
        for x in (115,1360):
            polygon(draw,[(x+60,300),(x+130,210),(x+200,300),(x+180,590),(x+80,590)],(*ink,245),(*accent,190),4)
            line(draw,[(x+105,350),(x+130,300),(x+158,350),(x+143,500)],(*light,220),6)
            for k in range(4):
                draw.ellipse((x-10+k*40,470-k*36,x+8+k*40,488-k*36),fill=(*accent,190))


def ground(im, floor, horizon, rng, accent):
    d = ImageDraw.Draw(im, "RGBA")
    # Far ridge, broad level floor, then quiet low-contrast texture under fighters.
    polygon(d, [(0, horizon), (160,horizon-18), (360,horizon+8), (590,horizon-28),
                (840,horizon+12),(1100,horizon-18),(1360,horizon+5),(W,horizon-22),(W,H),(0,H)], (*floor,255))
    for k in range(22):
        y = horizon + 55 + k*19
        alpha = max(8, 36-k)
        line(d, [(0,y),(W,y+rng.randrange(-7,7))], (*accent,alpha), rng.choice((1,1,2)))
    for _ in range(240):
        x, y = rng.randrange(W), rng.randrange(horizon+24,H)
        r = rng.choice((1,2,3,5))
        col = mix(floor, accent, rng.random()*.3)
        d.ellipse((x-r,y-r,x+r,y+r),fill=(*col,rng.randrange(12,54)))
    # Fine horizon light emphasizes the stage plane without obscuring silhouettes.
    line(d, [(0,horizon+2),(W,horizon+2)], (*accent,85), 3)


def create(scene_spec):
    filename, kind, top, sun, mid, floor = scene_spec
    rng = random.Random(8100 + SCENES.index(scene_spec)*997)
    im, horizon = base_sky(top, sun, kind, rng)
    d = ImageDraw.Draw(im, "RGBA")
    ridge(d, 550, (*mix(mid, (16,22,30), .25), 255), rng, 115)
    architecture(d, kind, (mix(mid,(8,12,22),.38), mid, mix(sun,(255,237,190),.4), sun), rng)
    # Scene-specific light shafts and distant atmospheric bands.
    if kind in ("dojo", "temple", "desert", "sky"):
        for x in (270, 730, 1220):
            polygon(d, [(x-65,180),(x+5,180),(x+150,610),(x+65,610)], (255,220,164,13))
    if kind == "volcano":
        for _ in range(22):
            x,y=rng.randrange(W),rng.randrange(280,660)
            d.ellipse((x,y,x+rng.randrange(2,7),y+rng.randrange(3,10)),fill=(255,139,52,rng.randrange(45,170)))
    if kind == "city":
        for x in range(0,W,112): line(d,[(x,150),(x+8,410)],(84,195,255,16),2)
    if kind == "mystic":
        for angle in range(0,360,30):
            rad=math.radians(angle)
            x=800+math.cos(rad)*260; y=390+math.sin(rad)*180
            d.ellipse((x-5,y-5,x+5,y+5),fill=(174,160,255,200))
    ground(im, floor, horizon, rng, sun)
    # Gentle vignette focuses attention on the central fight lane.
    vignette = Image.new("L", (W,H), 0)
    vp=vignette.load()
    for y in range(H):
        for x in range(W):
            dx=(x-W/2)/(W/2); dy=(y-H/2)/(H/2)
            v=max(0,min(74,int((dx*dx*.55+dy*dy*.45)*58)))
            vp[x,y]=v
    shade=Image.new("RGBA",(W,H),(3,7,14,0)); shade.putalpha(vignette)
    im=Image.alpha_composite(im,shade).convert("RGB")
    # Very subtle grain keeps large gradients from banding after JPEG encoding.
    px=im.load()
    for _ in range(W*H//75):
        x,y=rng.randrange(W),rng.randrange(H)
        r,g,b=px[x,y]; n=rng.choice((-3,-2,-1,1,2,3))
        px[x,y]=(max(0,min(255,r+n)),max(0,min(255,g+n)),max(0,min(255,b+n)))
    OUT.mkdir(parents=True,exist_ok=True)
    im.save(OUT/filename,"JPEG",quality=89,optimize=True,progressive=True,subsampling=1)
    print(f"{OUT/filename}: {W}x{H}")


if __name__ == "__main__":
    for spec in SCENES:
        create(spec)
