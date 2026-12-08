#!/usr/bin/env python3
"""
Processa os livros/gibis colocados em Livros/:
- Obras ilustradas/gibis (<= 50 páginas): converte para páginas JPEG otimizadas
  (reduzindo ~75-85% do tamanho!) + .book.json + capa para abrir direto no
  ReaderActivity em modo folha dupla (Horizontal) ou página gigante (Vertical).
- Livros longos (> 50 páginas): comprime o PDF com Ghostscript (-dPDFSETTINGS=/ebook)
  para envio leve a /sdcard/Books/.
"""
import glob
import json
import os
import re
import subprocess
from PIL import Image

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC_DIR = os.path.join(BASE, "Livros")
OUT_BOOKS = os.path.join(BASE, "backup", "user_books")
OUT_IMG = os.path.join(OUT_BOOKS, "img")
OUT_PDFS = os.path.join(OUT_BOOKS, "pdfs")
os.makedirs(OUT_IMG, exist_ok=True)
os.makedirs(OUT_PDFS, exist_ok=True)

COLORS = ["#DC2626", "#2563EB", "#16A34A", "#D97706", "#7C3AED", "#EC4899", "#0D9488", "#0284C7"]

def clean_title(fname):
    t = os.path.splitext(fname)[0]
    t = re.sub(r"^\d+\s+", "", t)
    t = t.replace("_", " ").replace("-", " ")
    t = re.sub(r"\s+", " ", t).strip()
    return t

def get_pages(pdf_path):
    out = subprocess.check_output(["pdfinfo", pdf_path], stderr=subprocess.DEVNULL).decode("utf-8", "ignore")
    for line in out.splitlines():
        if line.startswith("Pages:"):
            return int(line.split(":")[1].strip())
    return 0

total_before = 0
total_after = 0
pdfs = sorted(glob.glob(os.path.join(SRC_DIR, "*.pdf")))

for idx, pdf_path in enumerate(pdfs):
    fname = os.path.basename(pdf_path)
    orig_sz = os.path.getsize(pdf_path)
    total_before += orig_sz
    pages = get_pages(pdf_path)
    title = clean_title(fname)
    slug = "u_" + re.sub(r"[^a-z0-9]+", "_", title.lower()).strip("_")[:36]
    color = COLORS[idx % len(COLORS)]

    if pages <= 50:
        prefix = os.path.join(OUT_IMG, f"{slug}_p")
        for old in glob.glob(f"{prefix}*.jpg"):
            os.remove(old)
        subprocess.run(["pdftoppm", "-jpeg", "-r", "105", pdf_path, prefix], check=True)
        jpgs = sorted(glob.glob(f"{prefix}-*.jpg"))
        chapters = []
        out_bytes = 0
        for p_idx, jp in enumerate(jpgs, start=1):
            im = Image.open(jp)
            if im.width > 860 or im.height > 1060:
                im.thumbnail((860, 1060), Image.Resampling.LANCZOS)
            im.save(jp, "JPEG", quality=76, optimize=True)
            out_bytes += os.path.getsize(jp)
            chapters.append({
                "title": f"Página {p_idx}",
                "content": "",
                "image": f"/sdcard/Books/img/{os.path.basename(jp)}",
            })
            if p_idx == 1:
                cov = im.copy()
                cov.thumbnail((340, 460), Image.Resampling.LANCZOS)
                cov_path = os.path.join(OUT_BOOKS, f"{slug}.jpg")
                cov.save(cov_path, "JPEG", quality=80, optimize=True)
                out_bytes += os.path.getsize(cov_path)

        book_obj = {
            "id": slug,
            "title": title,
            "author": f"Gibi / Livro Ilustrado • {len(chapters)} págs",
            "color": color,
            "illustrated": True,
            "comic": True,
            "chapters": chapters,
        }
        jpath = os.path.join(OUT_BOOKS, f"{slug}.book.json")
        with open(jpath, "w", encoding="utf-8") as f:
            json.dump(book_obj, f, ensure_ascii=False)
        out_bytes += os.path.getsize(jpath)
        total_after += out_bytes
        print(f"ILUSTRADO ({pages:2d}p): {title[:38]:38s} | {orig_sz/1e6:5.1f} MB -> {out_bytes/1e6:4.1f} MB")
    else:
        out_pdf = os.path.join(OUT_PDFS, f"{slug}.pdf")
        subprocess.run([
            "gs", "-sDEVICE=pdfwrite", "-dCompatibilityLevel=1.4",
            "-dPDFSETTINGS=/ebook", "-dNOPAUSE", "-dQUIET", "-dBATCH",
            f"-sOutputFile={out_pdf}", pdf_path
        ], check=True)
        out_bytes = os.path.getsize(out_pdf)
        total_after += out_bytes
        print(f"PDF LONGO ({pages:3d}p): {title[:38]:38s} | {orig_sz/1e6:5.1f} MB -> {out_bytes/1e6:4.1f} MB")

print("-" * 75)
print(f"TOTAL: {total_before/1e6:.1f} MB -> {total_after/1e6:.1f} MB (economia de {(1 - total_after/max(1,total_before))*100:.0f}%)")
