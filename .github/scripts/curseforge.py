#!/usr/bin/env python3
"""Chooses and uploads the files for .github/workflows/publish-curseforge.yml.

    curseforge.py plan                                   checks the setup and writes the job lists
    curseforge.py upload <minecraft> <loader> <folder>   uploads the jar for that loader from the folder

Upload API: https://support.curseforge.com/en/support/solutions/articles/9000197321-curseforge-upload-api
"""
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

API = "https://minecraft.curseforge.com/api"
ROOT = Path(__file__).resolve().parents[2]
MOD_NAME = "Shepherd's Delight"
LOADERS = {"forge": "Forge", "neoforge": "NeoForge", "fabric": "Fabric"}

# Every build, oldest first. "versions" are the Minecraft versions the jars run on. Builds without a branch are targets in
# versions/. A new target needs a line here and an option in the workflow.
BUILDS = {
    "1.20.1": {"branch": "1.20.1", "versions": ["1.20.1"], "loaders": ["forge", "fabric"]},
    "1.21.1": {"branch": "1.21.1", "versions": ["1.21.1"]},
    "26.1": {"versions": ["26.1", "26.1.1", "26.1.2"]},
    "26.2": {"versions": ["26.2"]},
    "26.3": {"versions": ["26.3"]},
    "26.4": {"versions": ["26.4", "26.4.1"]},
}


def fail(message):
    print(f"::error::{message}")
    sys.exit(1)


def enabled(name):
    return os.environ.get(name) == "true"


def loaders_of(minecraft):
    return BUILDS[minecraft].get("loaders", list(LOADERS))


def loader_tags(minecraft, loader):
    """NeoForge for 1.20.1 runs the Forge jar, so that jar is listed for both."""
    return ["Forge", "NeoForge"] if (minecraft, loader) == ("1.20.1", "forge") else [LOADERS[loader]]


def relations(minecraft, loader):
    """The same dependencies as in the mod's own metadata, plus JEI where it exists."""
    if loader == "fabric":
        found = {"fabric-api": "requiredDependency", "farmers-delight-refabricated": "requiredDependency"}
    else:
        # Farmer's Delight has no official release for Forge 1.21.1 or for Forge and NeoForge 26.x
        required = (minecraft, loader) in {("1.20.1", "forge"), ("1.21.1", "neoforge")}
        found = {"farmers-delight": "requiredDependency" if required else "optionalDependency"}
    if loader != "forge" or not minecraft.startswith("26."):
        found["jei"] = "optionalDependency"
    return [{"slug": slug, "type": kind} for slug, kind in found.items()]


def project_id():
    properties = (ROOT / "gradle.properties").read_text(encoding="utf-8")
    match = re.search(r"^curseforge_project_id[ \t]*=[ \t]*(\S*)", properties, re.MULTILINE)
    value = match.group(1) if match else ""
    if value and not value.isdigit():
        fail(f"curseforge_project_id in gradle.properties has to be a number, not {value}")
    return value


def request(path, body=None, content_type=None):
    headers = {"X-Api-Token": os.environ.get("CURSEFORGE_TOKEN", ""), "User-Agent": "curseforge-upload"}
    if content_type:
        headers["Content-Type"] = content_type
    try:
        with urllib.request.urlopen(urllib.request.Request(API + path, body, headers), timeout=300) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        answer = " ".join(error.read().decode("utf-8", "replace").split())[:500]
        hint = " Check the CURSEFORGE_TOKEN secret and curseforge_project_id." if error.code in (401, 403, 404) else ""
        fail(f"CurseForge answered {error.code} to {path}: {answer}{hint}")
    except (OSError, ValueError) as error:
        fail(f"No usable answer from CurseForge to {path}: {error}")


def game_version_ids(names):
    """The IDs CurseForge uses for these versions, loaders and sides.

    Names aren't unique: it also has a "1.20.1" for Bukkit plugins and one for addons, so only the groups for mods count.
    """
    groups = {
        group["id"] for group in request("/game/version-types")
        if re.fullmatch(r"minecraft-\d+-\d+|modloader|environment", group["slug"])
    }
    known = {v["name"]: v["id"] for v in request("/game/versions") if v["gameVersionTypeID"] in groups}
    missing = [name for name in names if name not in known]
    if missing:
        fail(f"CurseForge doesn't know {', '.join(missing)}")
    return [known[name] for name in names]


def tags(minecraft, loader):
    return BUILDS[minecraft]["versions"] + loader_tags(minecraft, loader) + ["Client", "Server"]


def plan():
    targets = {file.stem for file in (ROOT / "versions").glob("*.properties")}
    listed = {name for name, build in BUILDS.items() if "branch" not in build}
    if targets != listed:
        fail(f"versions/ and BUILDS in curseforge.py don't match: {', '.join(sorted(targets ^ listed))}")

    choice = os.environ["MINECRAFT"]
    builds, files = [], []
    for minecraft, build in BUILDS.items():
        if choice not in ("all", minecraft) and not (choice == "26.x" and minecraft in listed):
            continue
        loaders = [loader for loader in loaders_of(minecraft) if enabled(loader.upper())]
        if not loaders:
            continue
        tasks = [f":{loader}:build" for loader in loaders]
        if "branch" not in build:
            tasks.append(f"-Pmc={minecraft}")
        builds.append({"minecraft": minecraft, "branch": build.get("branch", ""), "tasks": " ".join(tasks)})
        files += [{"minecraft": minecraft, "loader": loader} for loader in loaders]
    if not files:
        fail("Nothing to publish with these settings. NeoForge for 1.20.1 uses the Forge jar, so pick Forge for it.")

    problems = []
    if not project_id():
        problems.append("curseforge_project_id in gradle.properties is empty")
    if not os.environ.get("CURSEFORGE_TOKEN"):
        problems.append("the CURSEFORGE_TOKEN secret is missing")
    if problems and not enabled("DRY_RUN"):
        fail(f"Can't publish: {' and '.join(problems)}. The top of publish-curseforge.yml explains the setup.")
    for problem in problems:
        print(f"::warning::A real run would stop here: {problem}")
    if os.environ.get("CURSEFORGE_TOKEN"):
        game_version_ids(sorted({tag for file in files for tag in tags(**file)}))

    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        output.write(f"builds={json.dumps(builds)}\nfiles={json.dumps(files)}\n")
    print(f"{len(files)} files: " + ", ".join(f"{file['minecraft']} {file['loader']}" for file in files))


def upload(minecraft, loader, folder):
    jars = [jar for jar in Path(folder).rglob(f"shepherdsdelight-{loader}-*.jar") if not jar.stem.endswith("-sources")]
    if len(jars) != 1:
        fail(f"Expected one {loader} jar for {minecraft}, found {len(jars)}")
    jar = jars[0]
    # shepherdsdelight-fabric-26.4.x-26.4.1.jar: the Minecraft versions it is for, then the mod version
    label, version = jar.stem.removeprefix(f"shepherdsdelight-{loader}-").rsplit("-", 1)

    metadata = {
        "displayName": f"{MOD_NAME} v{version} {LOADERS[loader]} (Minecraft {label})",
        "changelog": (ROOT / "CHANGELOG.md").read_text(encoding="utf-8"),
        "changelogType": "markdown",
        "releaseType": os.environ["RELEASE_TYPE"],
        "relations": {"projects": relations(minecraft, loader)},
    }
    dependencies = ", ".join(f"{p['slug']} ({p['type'].removesuffix('Dependency')})" for p in metadata["relations"]["projects"])
    details = f"{jar.name} as {metadata['releaseType']} for {', '.join(tags(minecraft, loader))}; needs {dependencies}"
    if enabled("DRY_RUN"):
        report(f"🧪 **{metadata['displayName']}**, not uploaded: {details}")
        return
    metadata["gameVersions"] = game_version_ids(tags(minecraft, loader))

    boundary = uuid.uuid4().hex
    body = b"".join([
        f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\n'.encode(),
        b"Content-Type: application/json\r\n\r\n", json.dumps(metadata).encode(),
        f'\r\n--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'.encode(),
        b"Content-Type: application/java-archive\r\n\r\n", jar.read_bytes(),
        f"\r\n--{boundary}--\r\n".encode(),
    ])
    answer = request(f"/projects/{project_id()}/upload-file", body, f"multipart/form-data; boundary={boundary}")
    report(f"✅ **{metadata['displayName']}**, file {answer['id']}: {details}")


def report(line):
    print(line)
    if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary, "a", encoding="utf-8") as file:
            file.write(line + "\n")


if __name__ == "__main__":
    if sys.argv[1:] == ["plan"]:
        plan()
    elif len(sys.argv) == 5 and sys.argv[1] == "upload":
        upload(*sys.argv[2:])
    else:
        sys.exit(__doc__)
