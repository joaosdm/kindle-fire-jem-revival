#!/usr/bin/env python3
"""
Gera 4 livros infantis ilustrados para crianças de 2 anos (cores vivas, formas
amigáveis, sons de animais e histórias curtas por página) com ilustrações PNG
dedicadas e capas vibrantes, prontos para /sdcard/Books/ e /sdcard/Books/img/.
"""
import json
import math
import os
import sys
from PIL import Image, ImageDraw, ImageFont

OUT_DIR = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "backup", "books"
)
IMG_DIR = os.path.join(OUT_DIR, "img")
os.makedirs(IMG_DIR, exist_ok=True)

W, H = 640, 520


def get_font(size):
    for p in [
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    ]:
        if os.path.exists(p):
            return ImageFont.truetype(p, size)
    return ImageFont.load_default()


def draw_sky_and_ground(draw, sky_top, sky_bot, ground_col, hills=True):
    for y in range(H):
        t = y / float(H)
        r = int(sky_top[0] * (1 - t) + sky_bot[0] * t)
        g = int(sky_top[1] * (1 - t) + sky_bot[1] * t)
        b = int(sky_top[2] * (1 - t) + sky_bot[2] * t)
        draw.line([(0, y), (W, y)], fill=(r, g, b))
    if hills:
        draw.ellipse([-100, 310, 420, 560], fill=ground_col)
        draw.ellipse([240, 330, 760, 580], fill=ground_col)
    draw.rectangle([0, 390, W, H], fill=ground_col)


def draw_sun(draw, cx, cy, r=44):
    for i in range(12):
        ang = i * math.pi / 6
        x1 = cx + math.cos(ang) * (r + 8)
        y1 = cy + math.sin(ang) * (r + 8)
        x2 = cx + math.cos(ang) * (r + 24)
        y2 = cy + math.sin(ang) * (r + 24)
        draw.line([(x1, y1), (x2, y2)], fill=(253, 224, 71), width=7)
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(250, 204, 21), outline=(245, 158, 11), width=4)
    # Sorriso no sol
    draw.ellipse([cx - 16, cy - 10, cx - 8, cy - 2], fill=(120, 53, 15))
    draw.ellipse([cx + 8, cy - 10, cx + 16, cy - 2], fill=(120, 53, 15))
    draw.arc([cx - 14, cy - 2, cx + 14, cy + 16], 10, 170, fill=(120, 53, 15), width=4)


def draw_cloud(draw, cx, cy, s=1.0):
    c = (255, 255, 255)
    draw.ellipse([cx - 45 * s, cy - 22 * s, cx + 10 * s, cy + 24 * s], fill=c)
    draw.ellipse([cx - 15 * s, cy - 36 * s, cx + 45 * s, cy + 20 * s], fill=c)
    draw.ellipse([cx + 15 * s, cy - 20 * s, cx + 65 * s, cy + 24 * s], fill=c)


def draw_cute_eyes(draw, cx, cy, sep=28, r=9):
    for dx in (-sep, sep):
        draw.ellipse([cx + dx - r, cy - r, cx + dx + r, cy + r], fill=(30, 41, 59))
        draw.ellipse([cx + dx - r // 2, cy - r // 2, cx + dx - r // 2 + 4, cy - r // 2 + 4], fill=(255, 255, 255))


def draw_animal(kind):
    im = Image.new("RGB", (W, H), (224, 242, 254))
    d = ImageDraw.Draw(im)
    draw_sky_and_ground(d, (125, 211, 252), (224, 242, 254), (74, 222, 128))
    draw_sun(d, 550, 80, 38)
    draw_cloud(d, 110, 85, 1.0)
    cx, cy = 320, 295

    if kind == "vaca":
        # Corpo e cabeça da vaquinha
        d.rounded_rectangle([cx - 130, cy - 40, cx + 130, cy + 105], radius=55, fill=(255, 255, 255), outline=(51, 65, 85), width=5)
        d.ellipse([cx - 90, cy - 10, cx - 25, cy + 45], fill=(30, 41, 59))
        d.ellipse([cx + 30, cy + 10, cx + 95, cy + 75], fill=(30, 41, 59))
        # Cabeça
        d.ellipse([cx - 85, cy - 150, cx + 85, cy + 5], fill=(255, 255, 255), outline=(51, 65, 85), width=5)
        # Orelhas
        d.ellipse([cx - 125, cy - 125, cx - 65, cy - 85], fill=(255, 255, 255), outline=(51, 65, 85), width=4)
        d.ellipse([cx + 65, cy - 125, cx + 125, cy - 85], fill=(255, 255, 255), outline=(51, 65, 85), width=4)
        # Focinho rosa
        d.ellipse([cx - 58, cy - 60, cx + 58, cy + 10], fill=(251, 207, 232), outline=(219, 39, 119), width=4)
        d.ellipse([cx - 24, cy - 34, cx - 10, cy - 20], fill=(157, 23, 77))
        d.ellipse([cx + 10, cy - 34, cx + 24, cy - 20], fill=(157, 23, 77))
        draw_cute_eyes(d, cx, cy - 95, 30, 10)
    elif kind == "porquinho":
        d.ellipse([cx - 120, cy - 60, cx + 120, cy + 110], fill=(249, 168, 212), outline=(219, 39, 119), width=5)
        d.ellipse([cx - 85, cy - 155, cx + 85, cy + 5], fill=(251, 207, 232), outline=(219, 39, 119), width=5)
        d.polygon([(cx - 75, cy - 125), (cx - 95, cy - 180), (cx - 35, cy - 148)], fill=(244, 114, 182), outline=(219, 39, 119))
        d.polygon([(cx + 75, cy - 125), (cx + 95, cy - 180), (cx + 35, cy - 148)], fill=(244, 114, 182), outline=(219, 39, 119))
        d.ellipse([cx - 38, cy - 68, cx + 38, cy - 18], fill=(244, 114, 182), outline=(190, 24, 93), width=4)
        d.ellipse([cx - 18, cy - 52, cx - 6, cy - 36], fill=(157, 23, 77))
        d.ellipse([cx + 6, cy - 52, cx + 18, cy - 36], fill=(157, 23, 77))
        draw_cute_eyes(d, cx, cy - 105, 30, 10)
    elif kind == "patinho":
        # Lago azul
        d.ellipse([60, 350, 580, 495], fill=(56, 189, 248), outline=(14, 165, 233), width=5)
        d.ellipse([cx - 110, cy - 20, cx + 115, cy + 105], fill=(250, 204, 21), outline=(217, 119, 6), width=5)
        d.ellipse([cx - 65, cy - 155, cx + 75, cy - 15], fill=(253, 224, 71), outline=(217, 119, 6), width=5)
        # Bico laranja
        d.ellipse([cx + 45, cy - 88, cx + 125, cy - 48], fill=(249, 115, 22), outline=(194, 65, 12), width=4)
        draw_cute_eyes(d, cx + 5, cy - 100, 24, 9)
    elif kind == "galinha":
        d.ellipse([cx - 115, cy - 40, cx + 115, cy + 105], fill=(255, 251, 235), outline=(180, 83, 9), width=5)
        d.ellipse([cx - 75, cy - 145, cx + 75, cy - 5], fill=(255, 251, 235), outline=(180, 83, 9), width=5)
        # Crista vermelha
        for dx in (-26, 0, 26):
            d.ellipse([cx + dx - 16, cy - 178, cx + dx + 16, cy - 135], fill=(239, 68, 68))
        d.polygon([(cx - 18, cy - 68), (cx + 18, cy - 68), (cx, cy - 36)], fill=(249, 115, 22))
        draw_cute_eyes(d, cx, cy - 95, 26, 9)
    elif kind == "ovelha":
        # Corpo fofinho de nuvem
        for ang in range(0, 360, 45):
            rx = cx + math.cos(math.radians(ang)) * 75
            ry = cy + 20 + math.sin(math.radians(ang)) * 55
            d.ellipse([rx - 52, ry - 52, rx + 52, ry + 52], fill=(255, 255, 255), outline=(148, 163, 184), width=3)
        d.ellipse([cx - 62, cy - 125, cx + 62, cy - 5], fill=(51, 65, 85))
        d.ellipse([cx - 105, cy - 95, cx - 50, cy - 60], fill=(51, 65, 85))
        d.ellipse([cx + 50, cy - 95, cx + 105, cy - 60], fill=(51, 65, 85))
        d.ellipse([cx - 26, cy - 82, cx - 10, cy - 66], fill=(255, 255, 255))
        d.ellipse([cx + 10, cy - 82, cx + 26, cy - 66], fill=(255, 255, 255))
        d.ellipse([cx - 20, cy - 77, cx - 12, cy - 69], fill=(15, 23, 42))
        d.ellipse([cx + 12, cy - 77, cx + 20, cy - 69], fill=(15, 23, 42))
    elif kind == "cachorro":
        d.rounded_rectangle([cx - 110, cy - 30, cx + 110, cy + 105], radius=50, fill=(217, 119, 6), outline=(120, 53, 15), width=5)
        d.ellipse([cx - 82, cy - 150, cx + 82, cy + 10], fill=(245, 158, 11), outline=(120, 53, 15), width=5)
        # Orelhas caídas
        d.rounded_rectangle([cx - 118, cy - 115, cx - 64, cy - 15], radius=24, fill=(146, 64, 14))
        d.rounded_rectangle([cx + 64, cy - 115, cx + 118, cy - 15], radius=24, fill=(146, 64, 14))
        d.ellipse([cx - 20, cy - 55, cx + 20, cy - 28], fill=(30, 41, 59))
        d.ellipse([cx - 14, cy - 18, cx + 14, cy + 6], fill=(244, 114, 182))
        draw_cute_eyes(d, cx, cy - 95, 28, 10)
    return im


def draw_color_page(kind):
    im = Image.new("RGB", (W, H), (248, 250, 252))
    d = ImageDraw.Draw(im)
    cx, cy = 320, 260
    if kind == "amarelo":
        draw_sky_and_ground(d, (56, 189, 248), (186, 230, 253), (74, 222, 128))
        draw_sun(d, cx, 210, 95)
    elif kind == "vermelho":
        d.rectangle([0, 0, W, H], fill=(254, 242, 242))
        # Grande maçã vermelha sorridente
        d.ellipse([cx - 120, cy - 95, cx + 120, cy + 135], fill=(239, 68, 68), outline=(185, 28, 28), width=6)
        d.rectangle([cx - 10, cy - 150, cx + 10, cy - 85], fill=(120, 53, 15))
        d.ellipse([cx + 8, cy - 145, cx + 78, cy - 95], fill=(34, 197, 94), outline=(21, 128, 61), width=4)
        draw_cute_eyes(d, cx, cy - 10, 38, 12)
        d.arc([cx - 32, cy + 15, cx + 32, cy + 60], 10, 170, fill=(127, 29, 29), width=6)
    elif kind == "azul":
        d.rectangle([0, 0, W, H], fill=(224, 242, 254))
        # Baleia azul fofa no mar
        d.rectangle([0, 320, W, H], fill=(14, 165, 233))
        d.ellipse([cx - 150, cy - 70, cx + 125, cy + 110], fill=(37, 99, 235), outline=(30, 64, 175), width=5)
        d.polygon([(cx + 110, cy + 10), (cx + 185, cy - 45), (cx + 185, cy + 65)], fill=(37, 99, 235))
        # Jato de água
        d.arc([cx - 80, cy - 170, cx, cy - 60], 180, 330, fill=(56, 189, 248), width=10)
        d.arc([cx - 20, cy - 170, cx + 60, cy - 60], 210, 360, fill=(56, 189, 248), width=10)
        draw_cute_eyes(d, cx - 50, cy - 5, 28, 10)
    elif kind == "verde":
        d.rectangle([0, 0, W, H], fill=(236, 253, 245))
        # Sapinho verde feliz
        d.ellipse([cx - 125, cy - 65, cx + 125, cy + 120], fill=(34, 197, 94), outline=(21, 128, 61), width=6)
        d.ellipse([cx - 95, cy - 125, cx - 25, cy - 45], fill=(34, 197, 94), outline=(21, 128, 61), width=5)
        d.ellipse([cx + 25, cy - 125, cx + 95, cy - 45], fill=(34, 197, 94), outline=(21, 128, 61), width=5)
        d.ellipse([cx - 75, cy - 105, cx - 45, cy - 75], fill=(255, 255, 255))
        d.ellipse([cx + 45, cy - 105, cx + 75, cy - 75], fill=(255, 255, 255))
        d.ellipse([cx - 66, cy - 96, cx - 54, cy - 84], fill=(15, 23, 42))
        d.ellipse([cx + 54, cy - 96, cx + 66, cy - 84], fill=(15, 23, 42))
        d.arc([cx - 55, cy - 10, cx + 55, cy + 55], 10, 170, fill=(20, 83, 45), width=6)
    elif kind == "roxo":
        d.rectangle([0, 0, W, H], fill=(245, 243, 255))
        # Flor roxa com pétalas grandes
        for i in range(6):
            ang = i * math.pi / 3
            px = cx + math.cos(ang) * 90
            py = cy + math.sin(ang) * 90
            d.ellipse([px - 62, py - 62, px + 62, py + 62], fill=(168, 85, 247), outline=(107, 33, 168), width=5)
        d.ellipse([cx - 65, cy - 65, cx + 65, cy + 65], fill=(250, 204, 21), outline=(217, 119, 6), width=5)
        draw_cute_eyes(d, cx, cy - 10, 22, 8)
        d.arc([cx - 22, cy + 5, cx + 22, cy + 32], 10, 170, fill=(120, 53, 15), width=5)
    elif kind == "arcoiris":
        draw_sky_and_ground(d, (125, 211, 252), (224, 242, 254), (74, 222, 128))
        cols = [(239, 68, 68), (249, 115, 22), (250, 204, 21), (34, 197, 94), (59, 130, 246), (168, 85, 247)]
        for i, col in enumerate(cols):
            r = 250 - i * 24
            d.arc([cx - r, 390 - r, cx + r, 390 + r], 180, 360, fill=col, width=24)
        draw_cloud(d, 100, 370, 1.1)
        draw_cloud(d, 520, 370, 1.1)
    return im


def draw_pigs_page(step):
    im = Image.new("RGB", (W, H), (224, 242, 254))
    d = ImageDraw.Draw(im)
    draw_sky_and_ground(d, (125, 211, 252), (224, 242, 254), (74, 222, 128))
    draw_sun(d, 550, 80, 36)
    if step == 1:
        for px in (160, 320, 480):
            d.ellipse([px - 52, 260, px + 52, 365], fill=(251, 207, 232), outline=(219, 39, 119), width=4)
            d.ellipse([px - 22, 305, px + 22, 336], fill=(244, 114, 182))
            draw_cute_eyes(d, px, 290, 18, 6)
    elif step in (2, 3, 4):
        wall = (253, 224, 71) if step == 2 else ((180, 83, 9) if step == 3 else (220, 38, 38))
        roof = (234, 179, 8) if step == 2 else ((120, 53, 15) if step == 3 else (153, 27, 27))
        d.rectangle([180, 200, 460, 405], fill=wall, outline=(51, 65, 85), width=5)
        d.polygon([(145, 205), (320, 95), (495, 205)], fill=roof, outline=(51, 65, 85))
        d.rectangle([285, 295, 355, 405], fill=(120, 53, 15))
        d.rectangle([210, 235, 265, 285], fill=(186, 230, 253), outline=(51, 65, 85), width=4)
        d.rectangle([375, 235, 430, 285], fill=(186, 230, 253), outline=(51, 65, 85), width=4)
    elif step == 5:
        # Lobo soprando vento
        d.ellipse([100, 200, 280, 380], fill=(100, 116, 139), outline=(51, 65, 85), width=5)
        d.polygon([(115, 225), (105, 145), (170, 205)], fill=(71, 85, 105))
        d.polygon([(265, 225), (275, 145), (210, 205)], fill=(71, 85, 105))
        draw_cute_eyes(d, 190, 265, 32, 9)
        # Linhas de sopro
        for y in (260, 300, 340):
            d.arc([290, y - 20, 560, y + 25], 190, 350, fill=(255, 255, 255), width=8)
    else:
        # Casa de tijolos segura + 3 porquinhos felizes
        d.rectangle([210, 170, 430, 350], fill=(220, 38, 38), outline=(127, 29, 29), width=5)
        d.polygon([(185, 175), (320, 85), (455, 175)], fill=(153, 27, 27))
        for px in (180, 320, 460):
            d.ellipse([px - 42, 315, px + 42, 398], fill=(251, 207, 232), outline=(219, 39, 119), width=4)
            draw_cute_eyes(d, px, 345, 15, 5)
    return im


def draw_train_page(step):
    im = Image.new("RGB", (W, H), (224, 242, 254))
    d = ImageDraw.Draw(im)
    if step == 5:
        draw_sky_and_ground(d, (15, 23, 42), (30, 41, 59), (30, 58, 138))
        # Estrelas e lua
        d.ellipse([480, 55, 565, 140], fill=(253, 224, 71))
        for sx, sy in [(90, 70), (190, 120), (280, 60), (380, 105), (140, 180), (430, 170)]:
            d.ellipse([sx - 6, sy - 6, sx + 6, sy + 6], fill=(254, 240, 138))
    else:
        draw_sky_and_ground(d, (125, 211, 252), (224, 242, 254), (74, 222, 128))
        draw_sun(d, 550, 78, 36)
        draw_cloud(d, 120, 80, 1.0)
    # Trilhos
    d.rectangle([0, 398, W, 416], fill=(100, 116, 139))
    for x in range(10, W, 38):
        d.rectangle([x, 408, x + 18, 424], fill=(120, 53, 15))
    # Trenzinho colorido
    # Vagão traseiro (verde)
    d.rounded_rectangle([70, 275, 220, 380], radius=18, fill=(34, 197, 94), outline=(21, 128, 61), width=4)
    d.rectangle([95, 295, 140, 335], fill=(224, 242, 254))
    d.rectangle([155, 295, 200, 335], fill=(224, 242, 254))
    # Vagão do meio (amarelo)
    d.rounded_rectangle([240, 275, 385, 380], radius=18, fill=(250, 204, 21), outline=(202, 138, 4), width=4)
    d.rectangle([265, 295, 310, 335], fill=(224, 242, 254))
    d.rectangle([325, 295, 365, 335], fill=(224, 242, 254))
    # Locomotiva (azul + vermelho)
    d.rounded_rectangle([405, 235, 560, 380], radius=20, fill=(37, 99, 235), outline=(30, 64, 175), width=5)
    d.rectangle([490, 185, 535, 240], fill=(239, 68, 68), outline=(153, 27, 27), width=4)
    d.rectangle([425, 258, 475, 310], fill=(254, 240, 138))
    # Fumaça fofa
    draw_cloud(d, 495, 135, 0.55)
    # Rodas
    for wx in (110, 185, 275, 350, 445, 525):
        d.ellipse([wx - 24, 362, wx + 24, 410], fill=(30, 41, 59), outline=(250, 204, 21), width=4)
    return im


def make_cover(im, title, subtitle, accent):
    cov = im.resize((360, 440), Image.Resampling.LANCZOS)
    d = ImageDraw.Draw(cov)
    d.rectangle([0, 0, 360, 92], fill=accent)
    f1 = get_font(22)
    f2 = get_font(14)
    d.text((16, 18), title[:24], fill=(255, 255, 255), font=f1)
    d.text((16, 52), subtitle[:34], fill=(254, 249, 195), font=f2)
    return cov


BOOKS = [
    {
        "id": "kids_01_animais",
        "slug": "01_os_animais_da_fazenda",
        "title": "Os Animais da Fazenda",
        "author": "Livro Ilustrado • 2+ anos",
        "color": "#16A34A",
        "accent": (22, 163, 74),
        "pages": [
            ("A Vaquinha", "A vaquinha malhada come capim verdinho e faz:\n\nMUUUU! MUUUU!", lambda: draw_animal("vaca")),
            ("O Porquinho", "O porquinho rosa adora brincar no jardim e faz:\n\nOINC! OINC!", lambda: draw_animal("porquinho")),
            ("O Patinho", "O patinho amarelo nada feliz no lago azul e faz:\n\nQUÁ-QUÁ! QUÁ-QUÁ!", lambda: draw_animal("patinho")),
            ("A Galinha", "A galinha acorda bem cedinho para cantar e faz:\n\nCÓ-CÓ-CÓ!", lambda: draw_animal("galinha")),
            ("A Ovelhinha", "A ovelhinha tem lã fofinha como nuvem e faz:\n\nMÉÉÉ! MÉÉÉ!", lambda: draw_animal("ovelha")),
            ("O Cachorrinho", "O cachorrinho abana o rabinho de alegria e faz:\n\nAU-AU! AU-AU!", lambda: draw_animal("cachorro")),
        ],
    },
    {
        "id": "kids_02_cores",
        "slug": "02_cores_do_mundo",
        "title": "Cores do Mundo",
        "author": "Livro Ilustrado • 2+ anos",
        "color": "#EAB308",
        "accent": (202, 138, 4),
        "pages": [
            ("Amarelo do Sol", "O sol brilha lá no alto do céu!\n\nEle é bem AMARELO e quentinho.", lambda: draw_color_page("amarelo")),
            ("Vermelho da Maçã", "Olha a maçã docinha e redonda!\n\nEla é bem VERMELHA.", lambda: draw_color_page("vermelho")),
            ("Azul do Mar", "A baleia pula alegre nas ondas!\n\nO mar é bem AZUL.", lambda: draw_color_page("azul")),
            ("Verde do Sapinho", "O sapinho pula de folha em folha!\n\nEle é todo VERDE.", lambda: draw_color_page("verde")),
            ("Roxo da Flor", "A florzinha abre suas pétalas no jardim!\n\nEla é bem ROXA.", lambda: draw_color_page("roxo")),
            ("Todas as Cores!", "Quando a chuva encontra o sol nasce o ARCO-ÍRIS!\n\nCheio de cores lindas!", lambda: draw_color_page("arcoiris")),
        ],
    },
    {
        "id": "kids_03_porquinhos",
        "slug": "03_os_tres_porquinhos_ilustrado",
        "title": "Os Três Porquinhos",
        "author": "Clássico Ilustrado • 2+ anos",
        "color": "#EC4899",
        "accent": (219, 39, 119),
        "pages": [
            ("Três Irmãozinhos", "Era uma vez três porquinhos muito alegres.\n\nCada um construiu a sua casinha!", lambda: draw_pigs_page(1)),
            ("Casa de Palha", "O primeiro porquinho fez uma casinha amarela de palha bem rapidinho.", lambda: draw_pigs_page(2)),
            ("Casa de Madeira", "O segundo porquinho fez uma casinha marrom de madeira.", lambda: draw_pigs_page(3)),
            ("Casa de Tijolos", "O terceiro porquinho trabalhou com calma e fez uma casa forte de tijolos!", lambda: draw_pigs_page(4)),
            ("O Lobo Soprou!", "O lobo soprou bem forte:\n\nFUUUUUU!\n\nMas a casa de tijolos não caiu!", lambda: draw_pigs_page(5)),
            ("Todos Felizes!", "Os três porquinhos ficaram juntinhos, seguros e muito felizes!", lambda: draw_pigs_page(6)),
        ],
    },
    {
        "id": "kids_04_trenzinho",
        "slug": "04_viagem_do_trenzinho",
        "title": "A Viagem do Trenzinho",
        "author": "Livro Ilustrado • 2+ anos",
        "color": "#2563EB",
        "accent": (37, 99, 235),
        "pages": [
            ("Partindo!", "PIUÍÍÍ! PIUÍÍÍ!\n\nO trenzinho colorido está saindo para passear!", lambda: draw_train_page(1)),
            ("Nos Trilhos", "TCHUC-TCHUC! TCHUC-TCHUC!\n\nAs rodinhas giram bem depressa!", lambda: draw_train_page(2)),
            ("No Campo", "O trenzinho passa pelo campo verdinho cheio de flores.", lambda: draw_train_page(3)),
            ("Dando Tchau", "Tchau, sol! Tchau, nuvens!\n\nBoa viagem, trenzinho!", lambda: draw_train_page(4)),
            ("Noite Estrelada", "Chegou a noite com lua amarela e estrelinhas brilhando no céu!", lambda: draw_train_page(5)),
            ("Chegamos!", "PIUÍÍÍ!\n\nO trenzinho chegou em casa. Hora de descansar!", lambda: draw_train_page(6)),
        ],
    },
]

for b in BOOKS:
    chapters = []
    first_im = None
    for idx, (ptitle, ptext, fn) in enumerate(b["pages"], start=1):
        im = fn()
        if first_im is None:
            first_im = im
        img_name = f"{b['slug']}_p{idx}.png"
        im.save(os.path.join(IMG_DIR, img_name), optimize=True)
        chapters.append({
            "title": ptitle,
            "content": ptext,
            "image": f"/sdcard/Books/img/{img_name}",
        })
    cov = make_cover(first_im, b["title"], b["author"], b["accent"])
    cov.save(os.path.join(OUT_DIR, f"{b['slug']}.jpg"), quality=88)
    book_obj = {
        "id": b["id"],
        "title": b["title"],
        "author": b["author"],
        "color": b["color"],
        "illustrated": True,
        "chapters": chapters,
    }
    with open(os.path.join(OUT_DIR, f"{b['slug']}.book.json"), "w", encoding="utf-8") as f:
        json.dump(book_obj, f, ensure_ascii=False)
    print(f"OK: {b['title']} ({len(chapters)} páginas ilustradas)")
