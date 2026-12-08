#!/usr/bin/env python3
"""
Baixa livros completos em portugues de dominio publico (Project Gutenberg),
limpa cabecalhos/rodapes de licenca, divide em capitulos e salva em JSON
pronto para o ReaderActivity (/sdcard/Books/*.book.json).
"""
import json
import os
import re
import subprocess
import sys

BOOKS = [
    (30510, "Pérolas e Diamantes: Contos Infantis", "Irmãos Grimm", "#EC4899"),
    (28341, "Da Terra à Lua", "Júlio Verne", "#0284C7"),
    (22015, "As Minas de Salomão", "H. Rider Haggard", "#D97706"),
    (67740, "Iracema", "José de Alencar", "#059669"),
    (55752, "Dom Casmurro", "Machado de Assis", "#2563EB"),
    (33056, "Histórias Sem Data", "Machado de Assis", "#7C3AED"),
    (31347, "Contos", "Eça de Queirós", "#DC2626"),
    (54829, "Memórias Póstumas de Brás Cubas", "Machado de Assis", "#0D9488"),
]

OUT_DIR = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "backup", "books"
)
os.makedirs(OUT_DIR, exist_ok=True)


def strip_gutenberg(text: str) -> str:
    text = text.replace("\r\n", "\n").replace("\r", "\n")
    start_m = re.search(r"\*\*\*\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", text, re.I)
    if start_m:
        text = text[start_m.end():]
    end_m = re.search(r"\*\*\*\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*", text, re.I)
    if end_m:
        text = text[:end_m.start()]
    return text.strip()


def reflow_paragraphs(raw: str) -> str:
    # Junta quebras de linha duras de 72 colunas dentro do mesmo paragrafo
    blocks = re.split(r"\n\s*\n+", raw.strip())
    cleaned = []
    for b in blocks:
        lines = [ln.strip() for ln in b.split("\n") if ln.strip()]
        if not lines:
            continue
        joined = " ".join(lines)
        joined = re.sub(r"\s{2,}", " ", joined)
        cleaned.append(joined)
    return "\n\n".join(cleaned)


def split_chapters(text: str, book_title: str):
    # Detecta titulos de capitulos em romano ou CAPITULO/CAPÍTULO
    pat = re.compile(
        r"(?m)^(?:\s*(?:CAP[ÍI]TULO\s+[IVXLCDM0-9]+[^\n]*|[IVXLCDM]{1,6}\.?\s*(?:--|-|—)?\s*[^\n]{0,60}))$"
    )
    matches = list(pat.finditer(text))
    chapters = []
    if len(matches) >= 3:
        for idx, m in enumerate(matches):
            ch_title = re.sub(r"\s+", " ", m.group(0).strip())
            start = m.end()
            end = matches[idx + 1].start() if idx + 1 < len(matches) else len(text)
            body = reflow_paragraphs(text[start:end])
            if len(body) >= 180:
                chapters.append({"title": ch_title, "content": body})
    if len(chapters) < 2:
        # Fallback: divide em partes equilibradas de ~8000 caracteres por paragrafo
        full = reflow_paragraphs(text)
        paras = full.split("\n\n")
        cur, cur_len, part = [], 0, 1
        for p in paras:
            cur.append(p)
            cur_len += len(p)
            if cur_len >= 7500:
                chapters.append({"title": f"Parte {part}", "content": "\n\n".join(cur)})
                cur, cur_len, part = [], 0, part + 1
        if cur:
            chapters.append({"title": f"Parte {part}", "content": "\n\n".join(cur)})
    return chapters


for gid, title, author, color in BOOKS:
    url = f"https://www.gutenberg.org/ebooks/{gid}.txt.utf-8"
    print(f"Baixando [{gid}] {title}...")
    res = subprocess.run(["curl", "-fsSL", url], capture_output=True, text=True)
    if res.returncode != 0 or not res.stdout:
        print(f"  ERRO ao baixar {gid}")
        continue
    clean = strip_gutenberg(res.stdout)
    chapters = split_chapters(clean, title)
    total_chars = sum(len(c["content"]) for c in chapters)
    book_obj = {
        "id": f"gutenberg_{gid}",
        "title": title,
        "author": author,
        "color": color,
        "chapters": chapters,
    }
    slug = re.sub(r"[^a-z0-9]+", "_", title.lower()).strip("_")
    out_path = os.path.join(OUT_DIR, f"{slug}.book.json")
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(book_obj, f, ensure_ascii=False)
    print(f"  OK: {len(chapters)} capítulos, {total_chars:,} caracteres -> {os.path.basename(out_path)}")
