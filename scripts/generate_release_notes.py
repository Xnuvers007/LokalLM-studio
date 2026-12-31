#!/usr/bin/env python3
"""Generate a VersSuite-style GitHub Release caption for LokalLM Studio.

The script is intentionally dependency-free. It reads the APK files and
SHA256SUMS.txt from the release dist directory, extracts the matching section
from CHANGELOG.md when available, and builds an automatic commit changelog
from the previous Git tag.
"""

from __future__ import annotations

import argparse
import re
import subprocess
import sys
from pathlib import Path


def run_git(args: list[str]) -> str:
    result = subprocess.run(
        ["git", *args],
        check=False,
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
        text=True,
    )
    return result.stdout.strip() if result.returncode == 0 else ""


def previous_tag(current_tag: str) -> str:
    tags = run_git(
        ["tag", "--merged", "HEAD", "--sort=-v:refname", "--list", "v*.*.*"]
    ).splitlines()
    for tag in tags:
        tag = tag.strip()
        if tag and tag != current_tag:
            return tag
    return ""


def commit_changelog(repository: str, previous: str) -> list[str]:
    revision = f"{previous}..HEAD" if previous else "HEAD"
    output = run_git(
        [
            "log",
            revision,
            "--no-merges",
            "--max-count=100",
            "--pretty=format:%H%x09%s",
        ]
    )
    lines: list[str] = []
    for row in output.splitlines():
        if "\t" not in row:
            continue
        sha, subject = row.split("\t", 1)
        subject = subject.strip()
        if not subject:
            continue
        short_sha = sha[:7]
        if repository:
            lines.append(
                f"- {subject} "
                f"([{short_sha}](https://github.com/{repository}/commit/{sha}))"
            )
        else:
            lines.append(f"- {subject} (`{short_sha}`)")
    return lines


def changelog_section(path: Path, version: str) -> str:
    if not path.exists():
        return ""
    text = path.read_text(encoding="utf-8", errors="ignore")
    pattern = re.compile(
        rf"^##\s+(?:v)?{re.escape(version)}(?:\s|—|-|$).*?\n(.*?)(?=^##\s+|\Z)",
        flags=re.MULTILINE | re.DOTALL,
    )
    match = pattern.search(text)
    return match.group(1).strip() if match else ""


def human_size(size: int) -> str:
    value = float(size)
    for unit in ("B", "KB", "MB", "GB"):
        if value < 1024 or unit == "GB":
            return f"{value:.1f} {unit}" if unit != "B" else f"{int(value)} B"
        value /= 1024
    return f"{size} B"


def apk_rows(dist: Path, version: str) -> list[str]:
    definitions = [
        (
            "ARM64 (64-bit)",
            f"LokalLM-Studio-v{version}-arm64-v8a.apk",
            "HP Android modern. Ini pilihan yang disarankan untuk kebanyakan pengguna.",
        ),
        (
            "x86_64",
            f"LokalLM-Studio-v{version}-x86_64.apk",
            "Emulator Android, WSA, dan Chromebook x86_64.",
        ),
        (
            "Universal64",
            f"LokalLM-Studio-v{version}-universal64.apk",
            "Satu APK berisi arm64-v8a + x86_64. Ukurannya paling besar.",
        ),
    ]
    rows: list[str] = []
    for architecture, filename, recommendation in definitions:
        path = dist / filename
        size = human_size(path.stat().st_size) if path.exists() else "-"
        rows.append(
            f"| **{architecture}** | `{filename}` | {size} | {recommendation} |"
        )
    return rows


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", required=True, help="Version without v, e.g. 0.2.1")
    parser.add_argument("--tag", required=True, help="Git tag, e.g. v0.2.1")
    parser.add_argument("--repository", default="", help="owner/repository")
    parser.add_argument("--dist", default="dist", help="Directory containing APKs")
    parser.add_argument("--changelog", default="CHANGELOG.md")
    parser.add_argument(
        "--signing-mode",
        choices=("public-ci", "debug-fallback"),
        default="public-ci",
    )
    parser.add_argument("--output", default="release-notes.md")
    args = parser.parse_args()

    version = args.version.removeprefix("v")
    tag = args.tag if args.tag.startswith("v") else f"v{args.tag}"
    dist = Path(args.dist)
    previous = previous_tag(tag)
    commits = commit_changelog(args.repository, previous)
    manual_section = changelog_section(Path(args.changelog), version)

    checksum_path = dist / "SHA256SUMS.txt"
    checksums = (
        checksum_path.read_text(encoding="utf-8", errors="ignore").strip()
        if checksum_path.exists()
        else "Checksum belum tersedia."
    )

    lines: list[str] = [
        f"## 🚀 LokalLM Studio Release `{tag}`",
        "",
        "> **LokalLM Studio** adalah LM Studio mini untuk Android: download dan jalankan model AI lokal `.litertlm`/`.gguf` langsung di HP, chat multi-sesi, agent tools, web search, Files/Workspace, serta API + Web UI dari perangkat Android.",
        "",
        "Created by **Xnuvers007**.",
        "",
        "### 📦 Download Release APKs",
        "",
        "Pilih file APK yang sesuai dengan arsitektur perangkat Anda:",
        "",
        "| Architecture | APK File | Size | Recommended For |",
        "| --- | --- | ---: | --- |",
        *apk_rows(dist, version),
        "",
        "> ABI 32-bit `armeabi-v7a` dan `x86` tidak didukung karena native library LiteRT-LM yang dibundel hanya tersedia untuk 64-bit.",
        "",
    ]

    if args.signing_mode == "debug-fallback":
        lines.extend(
            [
                "> ⚠️ **Build tes:** APK ini ditandatangani dengan debug signing, bukan release key resmi. Signature-nya dapat berbeda dari APK release sebelumnya, sehingga Android mungkin meminta uninstall versi lama sebelum install.",
                "",
            ]
        )

    lines.extend(
        [
            "### 🔒 Checksums (SHA-256)",
            "",
            "```text",
            checksums,
            "```",
            "",
            "File `SHA256SUMS.txt` juga tersedia sebagai asset release.",
            "",
            "### 📝 Changelog / Catatan Perubahan",
            "",
        ]
    )

    if manual_section:
        lines.extend([manual_section, ""])

    if previous:
        if args.repository:
            compare_url = (
                f"https://github.com/{args.repository}/compare/{previous}...{tag}"
            )
            lines.append(f"Commits since `{previous}` ([Full Diff]({compare_url})):")
        else:
            lines.append(f"Commits since `{previous}`:")
    else:
        lines.append("Initial release commits:")

    lines.append("")
    if commits:
        lines.extend(commits)
    else:
        lines.append("- Tidak ada commit tambahan yang terdeteksi untuk release ini.")

    lines.extend(
        [
            "",
            "---",
            "",
            "### 📱 Quick Start",
            "",
            "1. Unduh APK yang sesuai. Untuk HP Android modern, pilih **arm64-v8a**.",
            "2. Install APK. Jika Android meminta izin install dari browser/file manager, izinkan hanya untuk sumber yang Anda percaya.",
            "3. Buka **LokalLM Studio**, lalu download model default ringan **Qwen3 0.6B INT4** dari dalam aplikasi.",
            "4. Setelah model selesai diunduh, tekan **Load**, lalu mulai chat. Model lokal dapat dipakai offline setelah terdownload.",
            "5. Untuk model lain, buka tab **Models**, cari katalog/Hugging Face, atau import file `.litertlm`/`.gguf` sendiri.",
            "6. API + Web UI dapat diaktifkan dari Settings. Untuk akses LAN/tunnel, selalu gunakan API token yang kuat.",
            "",
            "### ⚠️ Catatan",
            "",
            "- Model AI tidak dibundel di APK dan harus diunduh terpisah.",
            "- Kecepatan dan kemampuan model tergantung RAM, chipset, suhu HP, dan model yang dipilih.",
            "- Vision, audio, thinking, dan tool calling tergantung dukungan model.",
            "- Jangan bagikan API token, Hugging Face token, keystore, atau password signing ke siapa pun.",
            "",
        ]
    )

    if previous and args.repository:
        lines.append(
            f"**Full Changelog**: https://github.com/{args.repository}/compare/{previous}...{tag}"
        )
    elif args.repository:
        lines.append(
            f"**Commits**: https://github.com/{args.repository}/commits/{tag}"
        )

    output = Path(args.output)
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\n".join(lines).rstrip() + "\n", encoding="utf-8")
    print(f"Release notes written to {output}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
