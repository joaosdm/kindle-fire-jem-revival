#!/usr/bin/env python3
"""
Converte gibis e livros infantis ilustrados em PDF (ex.: Turma da Mônica oficial MPF,
Ziraldo, Ser Amigo da Água, Coleção PAIC) em páginas JPEG otimizadas para o tablet
(1920x1200) + arquivo .book.json com modo "comic": true para folhear 2 páginas por vez
direto no ReaderActivity!
"""
import glob
import json
import os
import subprocess
import sys
from PIL import Image

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PDF_DIR = os.path.join(BASE, "backup", "pdfs")
BOOKS_DIR = os.path.join(BASE, "backup", "books")
IMG_DIR = os.path.join(BOOKS_DIR, "img")
os.makedirs(IMG_DIR, exist_ok=True)

ITEMS = [
    ("00_turma_da_monica_eca.pdf", "00_a_turma_da_monica", "Turma da Mônica — Gibi Oficial", "Mauricio de Sousa • MPF (Gratuito)", "#DC2626"),
    ("01_ser_amigo_da_agua.pdf", "00_b_ser_amigo_da_agua", "Ser Amigo da Água", "Gibi Ilustrado • Turminha do MPF", "#0284C7"),
    ("02_ziraldo_gibi.pdf", "00_c_ziraldo_gibi", "O Olho do Consumidor", "Gibi Ilustrado • Ziraldo", "#D97706"),
    ("03_preservacao_ferroviaria.pdf", "00_d_preservacao_ferroviaria", "Aventura nos Trilhos", "Gibi Ilustrado • Turminha do MPF", "#16A34A"),
    ("04_ziraldo_direitos.pdf", "00_e_ziraldo_direitos", "Direitos das Crianças", "Gibi Ilustrado • Ziraldo", "#7C3AED"),
    ("05_saferdicas.pdf", "00_f_saferdicas", "SaferDicas em Quadrinhos", "Gibi Ilustrado • Turminha do MPF", "#0D9488"),
]

for pdf_name, slug, title, author, color in ITEMS:
    pdf_path = os.path.join(PDF_DIR, pdf_name)
    if not os.path.exists(pdf_path):
        print(f"SKIP (nao encontrado): {pdf_path}")
        continue

    prefix = os.path.join(IMG_DIR, f"{slug}_p")
    for old in glob.glob(f"{prefix}*.jpg"):
        os.remove(old)

    print(f"Convertendo {pdf_name} em páginas JPEG...")
    subprocess.run(["pdftoppm", "-jpeg", "-r", "110", pdf_path, prefix], check=True)
    pages = sorted(glob.glob(f"{prefix}-*.jpg"))
    chapters = []
    for idx, p in enumerate(pages, start=1):
        im = Image.open(p)
        if im.width > 920 or im.height > 1100:
            im.thumbnail((920, 1100), Image.Resampling.LANCZOS)
        im.save(p, "JPEG", quality=82, optimize=True)
        fname = os.path.basename(p)
        chapters.append({
            "title": f"Página {idx}",
            "content": "",
            "image": f"/sdcard/Books/img/{fname}",
        })
        if idx == 1:
            cov = im.copy()
            cov.thumbnail((360, 480), Image.Resampling.LANCZOS)
            cov.save(os.path.join(BOOKS_DIR, f"{slug}.jpg"), "JPEG", quality=85)

    book_obj = {
        "id": slug,
        "title": title,
        "author": author,
        "color": color,
        "illustrated": True,
        "comic": True,
        "chapters": chapters,
    }
    out_json = os.path.join(BOOKS_DIR, f"{slug}.book.json")
    with open(out_json, "w", encoding="utf-8") as f:
        json.dump(book_obj, f, ensure_ascii=False)
    print(f"  OK: {title} -> {len(chapters)} páginas reais convertidas!")
