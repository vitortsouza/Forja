#!/usr/bin/env python3
"""Gera o inventário de mídias de exercícios e alongamentos.

O CSV resultante usa ponto e vírgula como separador e UTF-8 com BOM para
abrir corretamente no Excel em português. A mídia dos exercícios é remota e
fica no aparelho em files/exercise_media. A mídia dos alongamentos fica nos
assets do APK.
"""

from __future__ import annotations

import csv
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "app" / "src" / "main" / "assets"
EXERCISES_JSON = ASSETS / "exercises" / "exercises.json"
STRETCHES_JSON = ASSETS / "stretches" / "stretches.json"
OUTPUT = ROOT / "docs" / "inventario_midias.csv"

LEVELS = {
    "beginner": "iniciante",
    "intermediate": "intermediário",
    "advanced": "avançado",
}

COLUMNS = [
    "tipo",
    "id",
    "slug",
    "bend_id",
    "nome",
    "nome_en",
    "grupo",
    "nivel",
    "equipamento",
    "animacao_pasta",
    "animacao_arquivo",
    "animacao_caminho",
    "animacao_existe",
    "animacao_bytes",
    "animacao_duracao_s",
    "imagem_pasta",
    "imagem_arquivo",
    "imagem_caminho",
    "imagem_existe",
    "origem",
    "url_animacao",
    "observacao",
]


def load_list(path: Path, key: str) -> list[dict]:
    with path.open(encoding="utf-8") as handle:
        data = json.load(handle)
    return data[key]


def probe_duration(path: Path) -> str:
    if not path.is_file():
        return ""
    try:
        result = subprocess.run(
            [
                "ffprobe",
                "-v",
                "error",
                "-show_entries",
                "format=duration",
                "-of",
                "default=noprint_wrappers=1:nokey=1",
                str(path),
            ],
            capture_output=True,
            text=True,
            check=True,
            timeout=15,
        )
        value = result.stdout.strip()
        if not value:
            return ""
        return f"{float(value):.3f}".rstrip("0").rstrip(".")
    except (OSError, subprocess.SubprocessError, ValueError):
        return ""


def asset_fields(asset_relative: str) -> tuple[str, str, str, str, str, str]:
    if not asset_relative:
        return ("", "", "", "", "", "")
    path = ASSETS / asset_relative
    folder = str(Path("app/src/main/assets") / Path(asset_relative).parent)
    name = path.name
    shown_path = str(Path("app/src/main/assets") / asset_relative)
    exists = "sim" if path.is_file() else "não"
    size = str(path.stat().st_size) if path.is_file() else ""
    return (folder, name, shown_path, exists, size, "")


def exercise_rows() -> list[dict]:
    rows = []
    for exercise in load_list(EXERCISES_JSON, "exercises"):
        video_file = exercise.get("videoFile") or ""
        image_file = exercise.get("imageFile") or ""
        video_path = f"files/exercise_media/{video_file}" if video_file else ""
        image_path = f"files/exercise_media/{image_file}" if image_file else ""
        rows.append(
            {
                "tipo": "exercicio",
                "id": exercise.get("slug", ""),
                "slug": exercise.get("slug", ""),
                "bend_id": "",
                "nome": exercise.get("name", ""),
                "nome_en": "",
                "grupo": exercise.get("muscleGroup", ""),
                "nivel": LEVELS.get(exercise.get("level", ""), exercise.get("level", "")),
                "equipamento": exercise.get("equipment", ""),
                "animacao_pasta": "files/exercise_media" if video_file else "",
                "animacao_arquivo": video_file,
                "animacao_caminho": video_path,
                "animacao_existe": "remoto" if video_file else "sem_arquivo",
                "animacao_bytes": "",
                "animacao_duracao_s": "",
                "imagem_pasta": "files/exercise_media" if image_file else "",
                "imagem_arquivo": image_file,
                "imagem_caminho": image_path,
                "imagem_existe": "remoto" if image_file else "sem_arquivo",
                "origem": "remota_baixada_no_aparelho",
                "url_animacao": exercise.get("videoUrl", ""),
                "observacao": "Mídia esperada em files/exercise_media no aparelho.",
            }
        )
    return rows


def stretch_rows() -> list[dict]:
    rows = []
    for stretch in load_list(STRETCHES_JSON, "stretches"):
        video_asset = stretch.get("videoAsset") or ""
        image_asset = stretch.get("imageAsset") or ""
        (
            video_folder,
            video_name,
            video_path,
            video_exists,
            video_size,
            _,
        ) = asset_fields(video_asset)
        (
            image_folder,
            image_name,
            image_path,
            image_exists,
            _,
            _,
        ) = asset_fields(image_asset)
        duration = probe_duration(ASSETS / video_asset) if video_asset else ""
        if not video_asset and not image_asset:
            observation = "Sem vídeo e sem imagem."
        elif not video_asset:
            observation = "Sem vídeo; usa a ilustração."
        elif not image_asset:
            observation = "Sem imagem; usa o vídeo."
        else:
            observation = ""
        rows.append(
            {
                "tipo": "alongamento",
                "id": str(stretch.get("id", "")),
                "slug": stretch.get("slug", ""),
                "bend_id": stretch.get("bendId", ""),
                "nome": stretch.get("name", ""),
                "nome_en": stretch.get("nameEn", ""),
                "grupo": stretch.get("area", ""),
                "nivel": "",
                "equipamento": "",
                "animacao_pasta": video_folder,
                "animacao_arquivo": video_name,
                "animacao_caminho": video_path,
                "animacao_existe": video_exists if video_asset else "sem_arquivo",
                "animacao_bytes": video_size,
                "animacao_duracao_s": duration,
                "imagem_pasta": image_folder,
                "imagem_arquivo": image_name,
                "imagem_caminho": image_path,
                "imagem_existe": image_exists if image_asset else "sem_arquivo",
                "origem": "asset_local",
                "url_animacao": "",
                "observacao": observation,
            }
        )
    return rows


def main() -> None:
    rows = exercise_rows() + stretch_rows()
    rows.sort(key=lambda row: (row["tipo"], row["grupo"], row["nome"], row["id"]))
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with OUTPUT.open("w", encoding="utf-8-sig", newline="") as handle:
        writer = csv.DictWriter(handle, fieldnames=COLUMNS, delimiter=";")
        writer.writeheader()
        writer.writerows(rows)

    exercises = sum(1 for row in rows if row["tipo"] == "exercicio")
    stretches = sum(1 for row in rows if row["tipo"] == "alongamento")
    missing_exercise_video = sum(
        1
        for row in rows
        if row["tipo"] == "exercicio" and row["animacao_existe"] == "sem_arquivo"
    )
    missing_stretch_video = sum(
        1
        for row in rows
        if row["tipo"] == "alongamento" and row["animacao_existe"] != "sim"
    )
    missing_stretch_image = sum(
        1
        for row in rows
        if row["tipo"] == "alongamento" and row["imagem_existe"] != "sim"
    )
    print(f"CSV: {OUTPUT}")
    print(f"Exercícios: {exercises}")
    print(f"Alongamentos: {stretches}")
    print(f"Total: {len(rows)}")
    print(f"Exercícios sem nome de vídeo: {missing_exercise_video}")
    print(f"Alongamentos sem arquivo de vídeo: {missing_stretch_video}")
    print(f"Alongamentos sem arquivo de imagem: {missing_stretch_image}")


if __name__ == "__main__":
    main()
