"""Publish the jars of a release to Modrinth, one Modrinth version per jar.

Usage: publish_modrinth.py <mod version> <folder with the release jars> [--dry-run]

Needs MODRINTH_TOKEN, a personal access token with the "Create versions" scope.
Versions that are already on Modrinth are skipped, so a failed run can be repeated.
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

API = os.environ.get("MODRINTH_API", "https://api.modrinth.com/v2")
PROJECT_ID = "UjFvYPA8"  # modrinth.com/mod/private-chests
FABRIC_API_ID = "P7dR8mSH"
REPO = Path(__file__).resolve().parents[2]


def report(line):
    """Print a result, and show it on the workflow run's Summary page as well."""
    print(line, flush=True)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as file:
            file.write(line + "\n")


def fail(reason):
    report(f"**Failed:** {reason}")
    sys.exit(1)


def request(path, body=None, headers=None):
    req = urllib.request.Request(API + path, data=body, headers={
        "User-Agent": "private-chests-release-workflow", **(headers or {})})
    try:
        with urllib.request.urlopen(req, timeout=120) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        fail(f"Modrinth answered {error.code} for {path}: {error.read().decode(errors='replace')}")


def read_properties(path):
    lines = path.read_text(encoding="utf-8").splitlines()
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def release_notes(version):
    """The <!-- modrinth --> summary of the changelog section, or else the section itself."""
    changelog = (REPO / "CHANGELOG.md").read_text(encoding="utf-8")
    section = re.search(rf"^## {re.escape(version)}(?!\S)[^\n]*\n(.*?)(?=^## |\Z)", changelog, re.S | re.M)
    if not section:
        fail(f"No CHANGELOG.md section found for version {version}")

    summary = re.search(r"<!--\s*modrinth\s*\n(.*?)-->", section[1], re.S)
    notes = summary[1] if summary else re.sub(r"^### Compatibility notes.*?(?=^### |\Z)", "", section[1], flags=re.S | re.M)
    notes = re.sub(r" \(#\d+(?:, #\d+)*\)", "", notes).strip()  # issue numbers do not link on Modrinth
    if not notes:
        fail(f"The CHANGELOG.md section for version {version} is empty")
    return notes


def covered_game_versions(minecraft_range, releases):
    """Every release a range like ~26.1 covers: 26.1, 26.1.1, 26.1.2, ..."""
    base = minecraft_range.removeprefix("~")
    if base == minecraft_range:
        fail(f"Unsupported minecraft_range {minecraft_range}, expected ~<version>")
    covered = [v for v in releases if v == base or v.startswith(base + ".")]
    if not covered:
        fail(f"Modrinth knows no Minecraft release matching {minecraft_range}")
    return covered


def upload(metadata, jar, token):
    boundary = uuid.uuid4().hex
    body = b"".join([
        f'--{boundary}\r\nContent-Disposition: form-data; name="data"\r\n'
        f"Content-Type: application/json\r\n\r\n{json.dumps(metadata)}\r\n".encode(),
        f'--{boundary}\r\nContent-Disposition: form-data; name="jar"; filename="{jar.name}"\r\n'
        "Content-Type: application/java-archive\r\n\r\n".encode(),
        jar.read_bytes(),
        f"\r\n--{boundary}--\r\n".encode(),
    ])
    return request("/version", body, {
        "Authorization": token, "Content-Type": f"multipart/form-data; boundary={boundary}"})


def main():
    dry_run = "--dry-run" in sys.argv
    version, jar_folder = [arg for arg in sys.argv[1:] if arg != "--dry-run"]
    token = os.environ.get("MODRINTH_TOKEN", "").strip()
    if not token and not dry_run:
        fail("The MODRINTH_TOKEN secret is not set")

    notes = release_notes(version)
    releases = [v["version"] for v in request("/tag/game_version") if v["version_type"] == "release"]
    published = {v["version_number"] for v in request(f"/project/{PROJECT_ID}/version")}

    # Oldest Minecraft first, so the newest one ends up on top of the project page
    targets = sorted((REPO / "versions").glob("*/gradle.properties"),
                     key=lambda path: [int(part) for part in path.parent.name.split(".")])
    uploads = []
    for target in targets:
        properties = read_properties(target)
        number = f"{version}+{target.parent.name}"
        jar = Path(jar_folder) / f"private-chests-{number}.jar"
        if not jar.is_file():
            fail(f"Missing jar {jar}")
        uploads.append((jar, {
            "project_id": PROJECT_ID,
            "name": f"Private Chests {number}",
            "version_number": number,
            "changelog": f"{notes}\n\nRequires Java {properties['java_version']}+.",
            "version_type": "release",
            "loaders": ["fabric"],
            "game_versions": covered_game_versions(properties["minecraft_range"], releases),
            "environment": "dedicated_server_only",
            "dependencies": [{"project_id": FABRIC_API_ID, "dependency_type": "required"}],
            "featured": False,
            "file_parts": ["jar"],
            "primary_file": "jar",
        }))

    if dry_run:
        report("Dry run, nothing is uploaded.\n")
    created = []
    for jar, metadata in uploads:
        number = metadata["version_number"]
        if number in published:
            report(f"- {number}: already on Modrinth, skipped")
        elif dry_run:
            report(f"- {number}: would be uploaded for Minecraft {', '.join(metadata['game_versions'])}")
        else:
            uploaded = upload(metadata, jar, token)
            created.append(uploaded["id"])
            report(f"- [{number}](https://modrinth.com/mod/{PROJECT_ID}/version/{uploaded['id']}): "
                   f"uploaded for Minecraft {', '.join(metadata['game_versions'])}")
    report(f"\nNotes:\n\n{notes}")

    # An accepted upload is no proof that it arrived complete
    for version_id in created:
        live = request(f"/version/{version_id}")
        if not (live.get("changelog") or "").strip() or not live.get("files"):
            fail(f"{live['version_number']} is on Modrinth but its notes or jar are missing")


if __name__ == "__main__":
    main()
