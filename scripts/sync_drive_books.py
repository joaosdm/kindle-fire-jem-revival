#!/usr/bin/env python3
import concurrent.futures
import os
import re
import shutil
import subprocess
import sys
import unicodedata
import zipfile
from xml.etree import ElementTree as ET

DRIVE_DIR = "/home/joao/GoogleDrive/Livros e Escrita/Livros"
STAGE_DIR = "/home/joao/Godot/Projeto Tablet/tmp_drive_books"
ADB_TARGET = "192.168.1.9:5555"

CAT_PREFIX = {
    "Quadrinhos e Tirinhas": "d_gibi_",
    "Infantil e Contos": "d_infantil_",
    "Clássicos e Literatura": "d_classico_",
    "Ficção Científica e Fantasia": "d_classico_",
    "Poesia e Crônicas": "d_classico_",
    "Literatura em Espanhol": "d_classico_",
    "Ciência e Tecnologia": "d_ciencia_",
    "História e Biografia": "d_ciencia_",
    "Psicologia e Filosofia": "d_ciencia_",
}


def norm_key(text: str) -> str:
    s = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode("ascii").lower()
    s = re.sub(r"\.(pdf|epub|book\.json|jpg)$", "", s)
    s = re.sub(r"^(00_[a-z]_|0[1-9]_|u_|d_(gibi|infantil|classico|ciencia)_)", "", s)
    s = re.sub(r"\b(compressed|epub|1|2|3|livro|pdf|completo|nova traducao.*)\b", " ", s)
    s = re.sub(r"[^a-z0-9]+", " ", s).strip()
    return s


def slugify(text: str, max_len: int = 44) -> str:
    s = unicodedata.normalize("NFKD", text).encode("ascii", "ignore").decode("ascii")
    s = re.sub(r"[^A-Za-z0-9]+", "_", s).strip("_")
    return s[:max_len].strip("_") or "Livro"


def get_tablet_existing_keys():
    out = subprocess.check_output(
        ["adb", "-s", ADB_TARGET, "shell", "ls /sdcard/Books/"],
        text=True, errors="ignore"
    )
    keys = set()
    raw_names = set()
    for line in out.splitlines():
        name = line.strip()
        if not name or name == "img":
            continue
        raw_names.add(name.lower())
        keys.add(norm_key(name))
    return keys, raw_names


def already_on_tablet(filename: str, existing_keys: set) -> bool:
    nk = norm_key(filename)
    if not nk:
        return True
    # Checa match exato ou substring forte contra livros ja existentes no tablet
    for ek in existing_keys:
        if not ek or len(ek) < 5:
            continue
        if nk == ek:
            return True
        # Match por palavras-chave fortes (ex: "dom casmurro", "menino maluquinho", "mafalda", "pequeno principe")
        if len(ek) >= 10 and (ek in nk or nk in ek):
            return True
    return False


def extract_pdf_cover(pdf_path: str, out_jpg: str):
    base = out_jpg[:-4]
    try:
        subprocess.run(
            ["pdftoppm", "-jpeg", "-f", "1", "-l", "1", "-scale-to", "340", pdf_path, base],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=25
        )
        for cand in (base + "-1.jpg", base + "-01.jpg", base + "-001.jpg"):
            if os.path.exists(cand):
                os.replace(cand, out_jpg)
                return True
    except Exception:
        pass
    return False


def compress_pdf(src_pdf: str, dst_pdf: str) -> tuple:
    orig_size = os.path.getsize(src_pdf)
    tmp_pdf = dst_pdf + ".tmp.pdf"
    try:
        subprocess.run(
            [
                "gs", "-sDEVICE=pdfwrite", "-dCompatibilityLevel=1.4",
                "-dPDFSETTINGS=/ebook",
                "-dColorImageResolution=110",
                "-dGrayImageResolution=110",
                "-dMonoImageResolution=150",
                "-dNOPAUSE", "-dQUIET", "-dBATCH",
                f"-sOutputFile={tmp_pdf}",
                src_pdf,
            ],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=120
        )
        if os.path.exists(tmp_pdf) and os.path.getsize(tmp_pdf) > 1024:
            comp_size = os.path.getsize(tmp_pdf)
            if comp_size < orig_size:
                os.replace(tmp_pdf, dst_pdf)
                return orig_size, comp_size
            os.remove(tmp_pdf)
    except Exception:
        if os.path.exists(tmp_pdf):
            try:
                os.remove(tmp_pdf)
            except Exception:
                pass
    shutil.copyfile(src_pdf, dst_pdf)
    return orig_size, orig_size


def convert_epub_to_book_json(src_epub: str, dst_json: str, dst_jpg: str, title: str, author: str):
    import json
    chapters = []
    cover_saved = False
    try:
        with zipfile.ZipFile(src_epub, "r") as zf:
            names = zf.namelist()
            # Tenta achar capa
            for n in names:
                nl = n.lower()
                if ("cover" in nl or "capa" in nl) and (nl.endswith(".jpg") or nl.endswith(".jpeg")):
                    with open(dst_jpg, "wb") as f:
                        f.write(zf.read(n))
                    cover_saved = True
                    break
            htmls = sorted([n for n in names if n.lower().endswith((".xhtml", ".html", ".htm"))])
            idx = 1
            for h in htmls:
                raw = zf.read(h).decode("utf-8", errors="ignore")
                raw = re.sub(r"(?is)<(script|style).*?>.*?</\1>", "", raw)
                raw = re.sub(r"(?i)</(p|div|h1|h2|h3|br|li)>", "\n", raw)
                txt = re.sub(r"<[^>]+>", "", raw)
                txt = re.sub(r"&nbsp;", " ", txt)
                txt = re.sub(r"&amp;", "&", txt)
                txt = re.sub(r"&quot;", '"', txt)
                txt = re.sub(r"&#\d+;", "", txt)
                txt = re.sub(r"\n{3,}", "\n\n", txt).strip()
                if len(txt) < 120:
                    continue
                first_line = txt.splitlines()[0].strip()[:60]
                chapters.append({"title": first_line or f"Capítulo {idx}", "content": txt})
                idx += 1
    except Exception as e:
        print(f"ERRO EPUB {src_epub}: {e}", flush=True)
        return False

    if not chapters:
        return False
    book_id = slugify(title, 32).lower()
    data = {
        "id": "d_" + book_id,
        "title": title,
        "author": author,
        "coverColor": "#1E3A8A",
        "chapters": chapters,
    }
    with open(dst_json, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False)
    return True


def process_one(task):
    src, rel_cat, fname, ext = task
    prefix = CAT_PREFIX.get(rel_cat, "d_classico_")
    stem = os.path.splitext(fname)[0]
    out_base = prefix + slugify(stem, 46)

    try:
        orig = os.path.getsize(src)
        if ext == ".epub":
            parts = [p.strip() for p in stem.split(" - ", 1)]
            title = parts[0]
            author = parts[1] if len(parts) > 1 else "Clássico"
            dst_json = os.path.join(STAGE_DIR, out_base + ".book.json")
            dst_jpg = os.path.join(STAGE_DIR, out_base + ".jpg")
            if os.path.exists(dst_json) and os.path.getsize(dst_json) > 512:
                ok = True
            else:
                ok = convert_epub_to_book_json(src, dst_json, dst_jpg, title, author)
            comp = os.path.getsize(dst_json) if ok and os.path.exists(dst_json) else 0
            return (fname, ok, orig, comp, [p for p in (dst_json, dst_jpg) if os.path.exists(p)])
        else:
            dst_pdf = os.path.join(STAGE_DIR, out_base + ".pdf")
            dst_jpg = os.path.join(STAGE_DIR, out_base + ".jpg")
            if os.path.exists(dst_pdf) and os.path.getsize(dst_pdf) > 1024:
                comp = os.path.getsize(dst_pdf)
            else:
                orig, comp = compress_pdf(src, dst_pdf)
            if not os.path.exists(dst_jpg):
                extract_pdf_cover(dst_pdf, dst_jpg)
            files = [dst_pdf]
            if os.path.exists(dst_jpg):
                files.append(dst_jpg)
            return (fname, True, orig, comp, files)
    except Exception as e:
        print(f"SKIP {fname}: {e}", flush=True)
        return (fname, False, 0, 0, [])


def main():
    os.makedirs(STAGE_DIR, exist_ok=True)
    existing_keys, _ = get_tablet_existing_keys()
    seen_drive_keys = set()
    seen_sizes = set()
    tasks = []
    skipped = 0

    for root, _, files in os.walk(DRIVE_DIR):
        rel_cat = os.path.relpath(root, DRIVE_DIR)
        for fname in sorted(files):
            ext = os.path.splitext(fname)[1].lower()
            if ext not in (".pdf", ".epub"):
                continue
            src = os.path.join(root, fname)
            size = os.path.getsize(src)
            if size < 1024:
                continue
            nk = norm_key(fname)
            if already_on_tablet(fname, existing_keys):
                skipped += 1
                continue
            if nk in seen_drive_keys or size in seen_sizes:
                skipped += 1
                continue
            seen_drive_keys.add(nk)
            seen_sizes.add(size)
            tasks.append((src, rel_cat, fname, ext))

    print(f"Encontrados {len(tasks)} livros novos para comprimir/converter ({skipped} ja existentes ou duplicados ignorados).", flush=True)

    total_orig = 0
    total_comp = 0
    all_out_files = []
    done = 0

    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as ex:
        for fname, ok, orig, comp, files in ex.map(process_one, tasks):
            done += 1
            if ok:
                total_orig += orig
                total_comp += comp
                all_out_files.extend(files)
            if done % 10 == 0 or done == len(tasks):
                print(f"Progresso compressao: {done}/{len(tasks)} ({total_orig/1024/1024:.1f} MB -> {total_comp/1024/1024:.1f} MB)", flush=True)

    pct = (1.0 - (total_comp / total_orig)) * 100.0 if total_orig > 0 else 0.0
    print(f"COMPRESSAO_CONCLUIDA: {len(tasks)} livros | {total_orig/1024/1024:.1f} MB -> {total_comp/1024/1024:.1f} MB (-{pct:.1f}%)", flush=True)

    # Envia em lote para /sdcard/Books/
    pushed = 0
    for fpath in all_out_files:
        r = subprocess.run(
            ["adb", "-s", ADB_TARGET, "push", fpath, "/sdcard/Books/" + os.path.basename(fpath)],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL
        )
        if r.returncode == 0:
            pushed += 1
        if pushed % 20 == 0 or pushed == len(all_out_files):
            print(f"Progresso envio ADB: {pushed}/{len(all_out_files)} arquivos", flush=True)

    shutil.rmtree(STAGE_DIR, ignore_errors=True)
    print(f"ALL_DRIVE_BOOKS_DONE: {pushed} arquivos enviados para /sdcard/Books/", flush=True)


if __name__ == "__main__":
    main()
