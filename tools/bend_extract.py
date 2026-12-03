#!/usr/bin/env python3
"""Extracao reproduzivel do catalogo de alongamentos do Bend para o Forja.

Etapas:
  parse     Converte a saida de `aapt2 dump resources` (EN e PT-BR) em JSON.
  download  Baixa ilustracoes e videos publicos para tools/bend_data/media.
  build     Gera tools/bend_data/catalog_v2.json.

Exemplo:
  python3 tools/bend_extract.py parse --base res_base.txt --pt res_pt.txt
  python3 tools/bend_extract.py download
  python3 tools/bend_extract.py build

O arquivo bend_public.json (100 rotinas e 199 exercicios) deve ser capturado
das paginas publicas de bend.com. Conteudo do Bend: uso pessoal local apenas.
"""
import argparse
import json
import re
import unicodedata
import urllib.request
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "tools/bend_data"
MEDIA = DATA / "media"
IMG = MEDIA / "images"
VID = MEDIA / "videos"
BASE_URL = "https://storage.googleapis.com/get-bend.appspot.com"
UA = {"User-Agent": "Mozilla/5.0"}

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

AREA_RULES = [
    ("hips", r"hip|butterfly|pigeon|frog|groin|adductor|90/90"),
    ("hamstrings", r"hamstring|forward fold|forward bend|toe touch|seated fold|good morning|wall hang"),
    ("quadriceps", r"quad|thigh"),
    ("glutes", r"glute|buttock|figure four|piriformis|bridge"),
    ("lower_back", r"lower back|cat|cow|cobra|sphinx|superman|aquaman|airplane|child|twist|spinal|spine|savasana"),
    ("neck", r"neck|chin|head"),
    ("shoulders", r"shoulder|eagle|arm cross|triceps|biceps|forearm|wrist|upward salute|arm circle|arm raise|arm swing|cactus|thread the needle"),
    ("chest", r"chest|doorway|pec"),
    ("calves", r"calf|calves"),
    ("ankles", r"ankle|foot|feet|toe"),
    ("core", r"plank|abs|abdominal|crunch|boat|dead bug|bird dog|leg lift|hollow|sit up|sit-up|russian"),
    ("legs", r"squat|lunge|split|balance|tree|warrior|side bend|skater|jump"),
]

BLOCK_RE = re.compile(r"(?m)^    resource 0x[0-9a-f]+ (string/\w+)\s*$")
VALUE_RE = re.compile(r'(?ms)^      \(([^)]*)\) "(.*)$')


def clean(value: str) -> str:
    if not value:
        return ""
    text = value.replace("\r\n", "\n").replace("\r", "\n")
    text = re.sub(r"\n {6}", "\n", text)
    text = text.replace('\\"', '"')
    return text.strip()


def slugify(value: str) -> str:
    text = unicodedata.normalize("NFD", value)
    text = "".join(c for c in text if unicodedata.category(c) != "Mn")
    return re.sub(r"[^a-z0-9]+", "-", text.lower()).strip("-")


def parse_resources(path: Path) -> dict:
    text = path.read_text(encoding="utf-8", errors="replace").replace("\r\n", "\n")
    parts = BLOCK_RE.split(text)
    out = {}
    for i in range(1, len(parts), 2):
        key, body = parts[i], parts[i + 1]
        values = {}
        for match in VALUE_RE.finditer(body):
            locale = match.group(1)
            value = match.group(2).rstrip()
            if value.endswith('"'):
                value = value[:-1]
            values[locale] = value
        if values:
            out[key] = values
    return out


def parse_command(base_path: Path, pt_path: Path) -> None:
    base = parse_resources(base_path)
    pt = parse_resources(pt_path)

    def value(key: str) -> str:
        return pt.get(key, {}).get("pt-rBR") or base.get(key, {}).get("") or ""

    exercises = {}
    for key in base:
        match = re.fullmatch(r"string/exercise_(\d+)_(name|tips|modifications|instructions)", key)
        if not match:
            continue
        index = int(match.group(1))
        field = match.group(2)
        exercises.setdefault(index, {})[field] = {
            "en": base[key].get("", ""),
            "pt": value(key),
        }

    routines = {}
    for key in base:
        match = re.fullmatch(r"string/routine_(\d+)_(title|description)", key)
        if not match:
            continue
        index = int(match.group(1))
        field = match.group(2)
        routines.setdefault(index, {})[field] = {
            "en": base[key].get("", ""),
            "pt": value(key),
        }

    DATA.mkdir(parents=True, exist_ok=True)
    out = DATA / "bend_resources.json"
    out.write_text(json.dumps({"exercises": exercises, "routines": routines}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"exercises={len(exercises)} routines={len(routines)} -> {out}")


def video_candidates(bend_id: str) -> list[str]:
    candidates = [bend_id]
    if bend_id[-1:].isalpha():
        candidates.append(bend_id[:-1])
        candidates.append(bend_id[:-1] + "a")
        candidates.append(bend_id + "a")
    else:
        candidates.append(bend_id + "a")
    return list(dict.fromkeys(candidates))


def head(url: str) -> tuple[bool, int]:
    try:
        request = urllib.request.Request(url, method="HEAD", headers=UA)
        with urllib.request.urlopen(request, timeout=30) as response:
            return response.status == 200, int(response.headers.get("Content-Length") or 0)
    except Exception:
        return False, 0


def download_one(bend_id: str, item: dict) -> dict:
    result = {"id": bend_id, "name": item["name"], "image": None, "video": None}
    image_path = IMG / f'image_{bend_id}_{item["image"]}.png'
    if not (image_path.exists() and image_path.stat().st_size > 0):
        url = f'{BASE_URL}/exercise_illustrations/image_{bend_id}_{item["image"]}.png'
        try:
            request = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(request, timeout=60) as response:
                image_path.write_bytes(response.read())
        except Exception as error:
            result["image_error"] = str(error)
    if image_path.exists() and image_path.stat().st_size > 0:
        result["image"] = image_path.name

    for candidate in video_candidates(bend_id):
        filename = f"video_{candidate}.mp4"
        video_path = VID / filename
        if video_path.exists() and video_path.stat().st_size > 0:
            result["video"] = filename
            break
        ok, _ = head(f"{BASE_URL}/videos/{filename}")
        if not ok:
            continue
        try:
            request = urllib.request.Request(f"{BASE_URL}/videos/{filename}", headers=UA)
            with urllib.request.urlopen(request, timeout=120) as response:
                video_path.write_bytes(response.read())
            result["video"] = filename
            result["video_bytes"] = video_path.stat().st_size
            break
        except Exception as error:
            result["video_error"] = str(error)
    return result


def download_command() -> None:
    IMG.mkdir(parents=True, exist_ok=True)
    VID.mkdir(parents=True, exist_ok=True)
    public = json.loads((DATA / "bend_public.json").read_text(encoding="utf-8"))
    items = sorted(public["exercises"].items())
    results = []
    with ThreadPoolExecutor(max_workers=8) as pool:
        futures = {pool.submit(download_one, bend_id, item): bend_id for bend_id, item in items}
        for index, future in enumerate(as_completed(futures), 1):
            result = future.result()
            results.append(result)
            status = "ok" if result["image"] and result["video"] else ("image-only" if result["image"] else "failed")
            print(f'{index}/{len(items)} {result["id"]} {status} {result["name"]}', flush=True)
    results.sort(key=lambda item: item["id"])
    (DATA / "media_manifest.json").write_text(json.dumps(results, ensure_ascii=False, indent=1), encoding="utf-8")
    print("images", sum(1 for item in results if item["image"]), "videos", sum(1 for item in results if item["video"]))
    print("no video", [(item["id"], item["name"]) for item in results if not item["video"]])


def guess_area(name: str) -> str:
    low = name.lower()
    for key, pattern in AREA_RULES:
        if re.search(pattern, low):
            return key
    return "full_body"


def build_command() -> None:
    current = json.loads((ROOT / "app/src/main/assets/stretches/stretches.json").read_text(encoding="utf-8"))
    resources = json.loads((DATA / "bend_resources.json").read_text(encoding="utf-8"))
    public = json.loads((DATA / "bend_public.json").read_text(encoding="utf-8"))
    manifest = {item["id"]: item for item in json.loads((DATA / "media_manifest.json").read_text(encoding="utf-8"))}
    current_by_id = {item["id"]: item for item in current["stretches"]}
    public_by_base = {
        int(re.sub(r"\D", "", item["id"])): item
        for item in public["exercises"].values()
    }

    stretches = []
    for key in sorted(resources["exercises"], key=int):
        index = int(key)
        item = resources["exercises"][key]
        old = current_by_id.get(index)
        name_en = clean(item.get("name", {}).get("en", ""))
        name = clean(item.get("name", {}).get("pt", "")) or name_en
        area_key = old["areaKey"] if old else guess_area(name_en)
        public_item = public_by_base.get(index)
        bend_id = public_item["id"] if public_item else f"{index:05d}"
        media = manifest.get(bend_id, {})
        image = media.get("image")
        video = media.get("video")
        stretches.append({
            "id": index,
            "bendId": bend_id,
            "slug": old["slug"] if old else f"stretch-{index}-{slugify(name_en)}",
            "name": name,
            "nameEn": name_en,
            "area": AREAS.get(area_key, "Corpo inteiro"),
            "areaKey": area_key,
            "kind": old["kind"] if old else "static",
            "tips": clean(item.get("tips", {}).get("pt", "")),
            "modifications": clean(item.get("modifications", {}).get("pt", "")),
            "instructions": clean(item.get("instructions", {}).get("pt", "")),
            "imageAsset": f"stretches/media/images/{image}" if image else None,
            "videoAsset": f"stretches/media/videos/{video}" if video else None,
        })

    resources_routines = resources["routines"]
    by_title = {}
    for routine_id, routine in resources_routines.items():
        title = clean(routine.get("title", {}).get("en", ""))
        by_title.setdefault(title, []).append(int(routine_id))
        by_title[title].sort()
    used = {title: 0 for title in by_title}

    current_by_title = {}
    for routine in current["routines"]:
        current_by_title.setdefault(routine["titleEn"], []).append(routine)
    for title in current_by_title:
        current_by_title[title].sort(key=lambda routine: int(routine["id"].split("-")[1]))

    routines = []
    for public_routine in public["routines"]:
        title_en = public_routine["title"].replace("&amp;", "&")
        routine_ids = by_title.get(title_en, [])
        if not routine_ids:
            continue
        occurrence = used.get(title_en, 0)
        routine_id = routine_ids[min(occurrence, len(routine_ids) - 1)]
        used[title_en] = occurrence + 1
        old_list = current_by_title.get(title_en, [])
        old = old_list[min(occurrence, len(old_list) - 1)] if old_list else None
        resources_routine = resources_routines.get(str(routine_id), {})
        area_key = old["areaKey"] if old else "full_body"
        steps = []
        for exercise in public_routine["exercises"]:
            base = int(re.sub(r"\D", "", exercise["id"]))
            if str(base) not in resources["exercises"]:
                continue
            steps.append({
                "stretchId": base,
                "bendId": exercise["id"],
                "seconds": int(exercise["duration"]),
                "nameEn": exercise["name"],
            })
        routines.append({
            "id": f"routine-{routine_id}",
            "slug": public_routine["slug"],
            "title": old["title"] if old else title_en,
            "titleEn": title_en,
            "description": clean(resources_routine.get("description", {}).get("pt", "")) or (old["description"] if old else ""),
            "areaKey": area_key,
            "area": AREAS.get(area_key, "Corpo inteiro"),
            "holdSeconds": steps[0]["seconds"] if steps else 30,
            "stretchIds": [step["stretchId"] for step in steps],
            "steps": steps,
        })

    routines.sort(key=lambda routine: int(routine["id"].split("-")[1]))
    catalog = {
        "version": 2,
        "source": "Bend 7.8.0 resources.arsc + bend.com public routine pages; personal local use only.",
        "stretches": stretches,
        "routines": routines,
    }
    out = DATA / "catalog_v2.json"
    out.write_text(json.dumps(catalog, ensure_ascii=False, indent=1), encoding="utf-8")
    print(
        f"stretches={len(stretches)} routines={len(routines)} "
        f"images={sum(1 for item in stretches if item['imageAsset'])} "
        f"videos={sum(1 for item in stretches if item['videoAsset'])} -> {out}"
    )


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    subparsers = parser.add_subparsers(dest="command", required=True)
    parse_parser = subparsers.add_parser("parse")
    parse_parser.add_argument("--base", type=Path, required=True)
    parse_parser.add_argument("--pt", type=Path, required=True)
    subparsers.add_parser("download")
    subparsers.add_parser("build")
    args = parser.parse_args()
    if args.command == "parse":
        parse_command(args.base, args.pt)
    elif args.command == "download":
        download_command()
    else:
        build_command()


if __name__ == "__main__":
    main()
