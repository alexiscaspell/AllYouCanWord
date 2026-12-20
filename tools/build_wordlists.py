#!/usr/bin/env python3
"""Build Worder word lists from pinned open sources."""

from __future__ import annotations

import hashlib
import io
import json
import re
import shutil
import tarfile
import unicodedata
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "tools" / ".cache"
SHARED_WORDS = ROOT / "shared" / "words"
ANDROID_WORDS = ROOT / "android" / "app" / "src" / "main" / "assets" / "words"
WEB_WORDS = ROOT / "web" / "public" / "words"

SOURCES = {
    "scowl": {
        "url": "https://downloads.sourceforge.net/project/wordlist/SCOWL/2020.12.07/scowl-2020.12.07.tar.gz",
        "filename": "scowl-2020.12.07.tar.gz",
        "sha256": "5587667caa20c4891390c2d42dbb4d5c4c3f41bee77af1457ece3ba23fb859cc",
    },
    "agid": {
        "url": "https://downloads.sourceforge.net/project/wordlist/AGID/2016.01.19/agid-2016.01.19.zip",
        "filename": "agid-2016.01.19.zip",
        "sha256": "561266f842d6aa09da09fbf68e919ee9e1d32bbdcd435e6a0df51546d35a4e91",
    },
    "rla_es": {
        "url": "https://github.com/sbosio/rla-es/releases/download/v2.9/es.oxt",
        "filename": "rla-es-v2.9-es.oxt",
        "sha256": "b08a1a0e3e044697f63a67184f591f7e2c37bbb53bbfbb4780bcbd84929d6e8c",
    },
}

SCOWL_LEVELS = (10, 20, 35, 40, 50, 55, 60, 70, 80, 95)
SCOWL_CATEGORIES = (
    "english-words",
    "american-words",
    "british-words",
    "british_z-words",
)
EN_ANSWER_MAX = 35
EN_HARD_MAX = 70
EN_GUESS_MAX = 95
ES_COMMON_ZIPF = 3.8
WORD_RE_EN = re.compile(r"^[a-z]{5}$")
WORD_RE_ES = re.compile(r"^[A-ZÑ]{5}$")


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def download(name: str) -> Path:
    meta = SOURCES[name]
    CACHE.mkdir(parents=True, exist_ok=True)
    dest = CACHE / meta["filename"]
    if not dest.exists() or sha256_file(dest) != meta["sha256"]:
        print(f"Downloading {name}...")
        with urllib.request.urlopen(meta["url"]) as response, dest.open("wb") as out:
            shutil.copyfileobj(response, out)
    actual = sha256_file(dest)
    if actual != meta["sha256"]:
        raise SystemExit(f"Checksum mismatch for {name}: {actual}")
    return dest


def extract_sources() -> dict[str, Path]:
    extracted = CACHE / "extracted"
    if extracted.exists():
        shutil.rmtree(extracted)
    extracted.mkdir(parents=True)

    scowl_tar = download("scowl")
    with tarfile.open(scowl_tar, "r:gz") as archive:
        archive.extractall(extracted)

    agid_zip = download("agid")
    with zipfile.ZipFile(agid_zip) as archive:
        archive.extractall(extracted)

    rla_zip = download("rla_es")
    rla_dir = extracted / "rla-es"
    rla_dir.mkdir()
    with zipfile.ZipFile(rla_zip) as archive:
        archive.extract("es.aff", rla_dir)
        archive.extract("es.dic", rla_dir)
        archive.extract("LICENSE.md", rla_dir)
        archive.extract("MPL-1.1.txt", rla_dir)

    return {
        "scowl": extracted / "scowl-2020.12.07",
        "agid": extracted / "agid-2016.01.19",
        "rla": rla_dir,
    }


def read_word_file(path: Path) -> set[str]:
    words = set()
    for line in path.read_text(encoding="latin-1").splitlines():
        word = line.strip().lower()
        if word:
            words.add(word)
    return words


def scowl_words(scowl_dir: Path, max_level: int) -> set[str]:
    words: set[str] = set()
    final = scowl_dir / "final"
    for category in SCOWL_CATEGORIES:
        for level in SCOWL_LEVELS:
            if level > max_level:
                continue
            path = final / f"{category}.{level}"
            if path.exists():
                words.update(read_word_file(path))
    return {word for word in words if WORD_RE_EN.match(word)}


def load_blocked_english(scowl_dir: Path) -> set[str]:
    blocked: set[str] = set()
    misc = scowl_dir / "misc"
    for name in ("offensive.1", "offensive.2", "profane.1", "profane.3"):
        path = misc / name
        if path.exists():
            blocked.update(read_word_file(path))
    return {word for word in blocked if WORD_RE_EN.match(word)}


def parse_agid(agid_dir: Path) -> tuple[set[str], set[str]]:
    lemmas: set[str] = set()
    inflections: set[str] = set()
    infl = agid_dir / "infl.txt"
    for raw in infl.read_text(encoding="latin-1").splitlines():
        line = raw.strip()
        if not line or ":" not in line:
            continue
        left, right = line.split(":", 1)
        lemma = left.split()[0].lower()
        if lemma.isalpha():
            lemmas.add(lemma)
        for part in right.split("|"):
            token = part.strip().split()[0] if part.strip() else ""
            token = re.sub(r"[^A-Za-z]", "", token).lower()
            if token:
                inflections.add(token)
    return lemmas, inflections


def is_english_lemma(word: str, lemmas: set[str], inflections: set[str]) -> bool:
    if word in lemmas:
        return True
    if word in inflections:
        return False
    return True


def normalize_spanish(word: str) -> str:
    protected = word.replace("ñ", "\u0001").replace("Ñ", "\u0001")
    decomposed = unicodedata.normalize("NFD", protected)
    stripped = "".join(ch for ch in decomposed if unicodedata.category(ch) != "Mn")
    return stripped.replace("\u0001", "Ñ").upper()


def load_excluded() -> set[str]:
    path = ROOT / "tools" / "excluded_answers.txt"
    words = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip().lower()
        if line and not line.startswith("#"):
            words.add(normalize_spanish(line))
            words.add(line.upper())
    return words


def expand_spanish(rla_dir: Path) -> tuple[set[str], set[str]]:
    import subprocess

    unmunch = shutil.which("unmunch")
    if not unmunch:
        raise SystemExit("unmunch is required to expand the Spanish Hunspell dictionary")

    lemmas: set[str] = set()
    dic_path = rla_dir / "es.dic"
    for raw in dic_path.read_text(encoding="utf-8").splitlines()[1:]:
        stem = raw.split("/", 1)[0].strip()
        if stem and stem[0].islower():
            normalized = normalize_spanish(stem)
            if WORD_RE_ES.match(normalized):
                lemmas.add(normalized)

    expanded = subprocess.check_output(
        [unmunch, str(rla_dir / "es.dic"), str(rla_dir / "es.aff")],
        stderr=subprocess.DEVNULL,
    ).decode("utf-8", errors="replace")
    guesses: set[str] = set()
    for raw in expanded.splitlines():
        word = raw.strip()
        if not word:
            continue
        normalized = normalize_spanish(word)
        if WORD_RE_ES.match(normalized):
            guesses.add(normalized)
    guesses.update(lemmas)
    return lemmas, guesses


def spanish_zipf(word: str) -> float:
    from wordfreq import zipf_frequency

    plain = word.lower().replace("ñ", "n")
    candidates = {word.lower(), plain}
    return max(zipf_frequency(candidate, "es") for candidate in candidates)


def write_list(path: Path, words: set[str]) -> None:
    path.write_text("".join(f"{word}\n" for word in sorted(words)), encoding="utf-8")


def copy_outputs() -> None:
    for dest in (ANDROID_WORDS, WEB_WORDS):
        dest.mkdir(parents=True, exist_ok=True)
        for src in SHARED_WORDS.glob("*.txt"):
            shutil.copy2(src, dest / src.name)


def build() -> None:
    paths = extract_sources()
    excluded = load_excluded()
    blocked_en = load_blocked_english(paths["scowl"])
    lemmas, inflections = parse_agid(paths["agid"])

    en_guess_src = scowl_words(paths["scowl"], EN_GUESS_MAX) - blocked_en
    en_hard_src = scowl_words(paths["scowl"], EN_HARD_MAX) - blocked_en
    en_common_src = scowl_words(paths["scowl"], EN_ANSWER_MAX) - blocked_en
    en_common = {
        word.upper()
        for word in en_common_src
        if is_english_lemma(word, lemmas, inflections) and word.upper() not in excluded
    }
    en_hard = {
        word.upper()
        for word in en_hard_src
        if is_english_lemma(word, lemmas, inflections)
        and word.upper() not in en_common
        and word.upper() not in excluded
    }
    en_guesses = {word.upper() for word in en_guess_src} | en_common | en_hard

    es_lemmas, es_guesses = expand_spanish(paths["rla"])
    es_lemmas = {word for word in es_lemmas if word not in excluded}
    es_guesses = set(es_guesses)
    es_common = {word for word in es_lemmas if spanish_zipf(word) >= ES_COMMON_ZIPF}
    es_hard = es_lemmas - es_common
    es_guesses |= es_lemmas

    outputs = {
        "en_answers_common.txt": en_common,
        "en_answers_hard.txt": en_hard,
        "en_guesses.txt": en_guesses,
        "es_answers_common.txt": es_common,
        "es_answers_hard.txt": es_hard,
        "es_guesses.txt": es_guesses,
    }

    SHARED_WORDS.mkdir(parents=True, exist_ok=True)
    for name, words in outputs.items():
        if not words:
            raise SystemExit(f"{name} is empty")
        write_list(SHARED_WORDS / name, words)

    for answers_name, guesses_name in (
        ("en_answers_common.txt", "en_guesses.txt"),
        ("en_answers_hard.txt", "en_guesses.txt"),
        ("es_answers_common.txt", "es_guesses.txt"),
        ("es_answers_hard.txt", "es_guesses.txt"),
    ):
        missing = outputs[answers_name] - outputs[guesses_name]
        if missing:
            raise SystemExit(f"{answers_name} has answers missing from guesses: {sorted(missing)[:10]}")

    copy_outputs()
    summary = {name: len(words) for name, words in outputs.items()}
    (SHARED_WORDS / "summary.json").write_text(json.dumps(summary, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(summary, indent=2))


if __name__ == "__main__":
    build()
