#!/usr/bin/env python3
"""Gera app/src/main/assets/stretches/stretches.json a partir das strings do Bend.

Entrada: JSON com {"en": {chave: [valores]}, "pt": {chave: [valores]}}
(extraido de resources.arsc do APK do Bend com aapt2 dump resources).

Uso: python3 tools/generate_stretches.py /caminho/strings.json

A distribuicao de areas e a composicao das rotinas sao heuristicas baseadas
nos nomes dos exercicios; o Bend nao expoe esses metadados nos recursos.
Conteudo proprietario do Bend: apenas uso pessoal local.
"""
import json
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/assets/stretches/stretches.json"

AREAS = {
    "hips": "Quadril",
    "hamstrings": "Posteriores",
    "quadriceps": "Quadriceps",
    "glutes": "Gluteos",
    "lower_back": "Lombar",
    "neck": "Pescoco",
    "shoulders": "Ombros",
    "chest": "Peito",
    "calves": "Panturrilhas",
    "ankles": "Pes e Tornozelos",
    "core": "Core",
    "legs": "Pernas",
    "full_body": "Corpo inteiro",
}

RULES = [
    ("hips", r"hip|butterfly|pigeon|frog|groin|adductor"),
    ("hamstrings", r"hamstring|forward fold|forward bend|toe touch|seated fold|good morning"),
    ("quadriceps", r"quad|thigh"),
    ("glutes", r"glute|buttock|figure four|piriformis"),
    ("lower_back", r"lower back|cat|cow|cobra|sphinx|bridge|superman|aquaman|airplane|child|twist|spinal|spine|savasana"),
    ("neck", r"neck|chin|head"),
    ("shoulders", r"shoulder|eagle|arm cross|triceps|biceps|forearm|wrist|upward salute|arm circle|arm raise|arm swing"),
    ("chest", r"chest|doorway|pec"),
    ("calves", r"calf|calves"),
    ("ankles", r"ankle|foot|feet|toe"),
    ("core", r"plank|abs|abdominal|crunch|boat|dead bug|bird dog|leg lift|hollow|sit up|sit-up|russian"),
    ("legs", r"squat|lunge|split|balance|tree|warrior|side bend|skater|jump"),
]

ROUTINE_AREA = [
    ("hips", r"^hips|^long hips|pelvic"),
    ("hamstrings", r"hamstring"),
    ("lower_back", r"lower back|lengthen|posture reset|posture stabilizer|posture power|tech neck|twists"),
    ("neck", r"^neck"),
    ("shoulders", r"^shoulders"),
    ("chest", r"^chest"),
    ("quadriceps", r"^quads"),
    ("core", r"core|abs|planks|squats|arms|^back$|pelvic floor"),
    ("ankles", r"feet & ankles"),
    ("legs", r"splits|lower body|pre-run|post-run"),
    ("full_body", r".*"),
]


def slugify(text):
    text = unicodedata.normalize("NFD", text)
    text = "".join(c for c in text if unicodedata.category(c) != "Mn")
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def main():
    data = json.load(open(sys.argv[1], encoding="utf-8"))
    en = data["en"]
    pt = data["pt"]

    def value(key, lang="en"):
        vals = data[lang].get(key) or en.get(key) or []
        return vals[0] if vals else ""

    stretches = []
    for key, names in en.items():
        m = re.match(r"exercise_(\d+)_name$", key)
        if not m:
            continue
        idx = int(m.group(1))
        name_en = names[0]
        name = value(f"exercise_{idx}_name", "pt") or name_en
        low = name_en.lower()
        area = "full_body"
        for area_key, pattern in RULES:
            if re.search(pattern, low):
                area = area_key
                break
        kind = "static"
        if re.search(r"hold", low):
            kind = "isometric"
        elif re.search(r"flow|pulse|swing|circle|dynamic|wave|walk", low):
            kind = "dynamic"
        stretches.append({
            "id": idx,
            "slug": f"stretch-{idx}-{slugify(name_en)}",
            "name": name,
            "nameEn": name_en,
            "area": AREAS[area],
            "areaKey": area,
            "kind": kind,
            "tips": value(f"exercise_{idx}_tips", "pt"),
            "modifications": value(f"exercise_{idx}_modifications", "pt"),
        })
    stretches.sort(key=lambda s: s["id"])

    by_area = {}
    for s in stretches:
        by_area.setdefault(s["areaKey"], []).append(s["id"])

    routines = []
    for key, titles in en.items():
        m = re.match(r"routine_(\d+)_title$", key)
        if not m:
            continue
        idx = int(m.group(1))
        padded = m.group(1)
        title_en = titles[0]
        title = value(f"routine_{padded}_title", "pt") or title_en
        description = value(f"routine_{padded}_description", "pt") or value(f"routine_{padded}_description")
        low = title_en.lower()
        area = "full_body"
        for area_key, pattern in ROUTINE_AREA:
            if re.search(pattern, low):
                area = area_key
                break
        pool = list(by_area.get(area, []))
        if area != "full_body":
            pool += by_area.get("full_body", [])[:6]
        if len(pool) < 4:
            pool += [s["id"] for s in stretches][:8]
        count = 8 if "full body" in low or "expert" in low else 6
        ids = pool[:count]
        hold = 60 if "long" in low or "sleep" in low or "relax" in low else 30
        routines.append({
            "id": f"routine-{idx}",
            "title": title,
            "titleEn": title_en,
            "description": description,
            "areaKey": area,
            "area": AREAS[area],
            "holdSeconds": hold,
            "stretchIds": ids,
        })
    routines.sort(key=lambda r: int(r["id"].split("-")[1]))

    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps({"stretches": stretches, "routines": routines}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"stretches={len(stretches)} routines={len(routines)} -> {OUT}")


if __name__ == "__main__":
    main()
