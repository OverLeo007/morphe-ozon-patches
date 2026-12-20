"""Verify the official Ozon APK and test a candidate in a disposable CI checkout."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

PACKAGE = "ru.ozon.app.android"
SIGNER = "c8fe81752c60f867f7801e4059a9989c660351d459323f22d9bc949182fd6d61"
DESKTOP_SHA256 = "7d6a28a58bd772f80646f6c4aa3bf5fae7836ded0702705750a5bd5d6144b583"
TARGET = Path("patches/src/main/kotlin/local/ozon/Target.kt")
VERSION = r"(?:0|[1-9][0-9]{0,8})(?:\.(?:0|[1-9][0-9]{0,8})){2}"
CODE = r"[1-9][0-9]{0,9}"
PATCHES = {
    "Disable Ozon Sentry reports", "Limit AppsFlyer attribution",
    "Hide Ozon ad widgets", "Hide Ozon floating promo",
    "Hide Ozon grid banners", "Hide Ozon one-ruble hint",
}


def require(ok, message):
    if not ok:
        raise ValueError(message)


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def summary(text):
    print(text, flush=True)
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
            print(text, file=out)


def details(version, code):
    require(re.fullmatch(VERSION, version) and re.fullmatch(CODE, code)
            and int(code) <= 2_100_000_000, "Unexpected version or versionCode")
    return version, int(code)


def render(version, code):
    return ('package local.ozon\n'
            f'internal const val VERSION = "{version}"\n'
            f'internal const val CODE = {code}\n')


def current():
    source = TARGET.read_text(encoding="utf-8")
    match = re.fullmatch(r'package local\.ozon\ninternal const val VERSION = "([^"]+)"\n'
                         r'internal const val CODE = ([0-9]+)\n?', source)
    require(match, "Unexpected Target.kt, review it manually")
    return details(*match.groups())


def newer(old, candidate):
    if old == candidate:
        return False
    version, code = candidate
    require(code > old[1] and tuple(map(int, version.split("."))) >= tuple(map(int, old[0].split("."))),
            "Older or conflicting APK, refusing automatic release")
    return True


def tool_output(*args):
    return subprocess.check_output(args, encoding="utf-8", timeout=150)


def inspect_apk(apk, tools, original):
    if original:
        cert = tool_output("java", "-jar", tools / "lib/apksigner.jar", "verify", "--print-certs", apk)
        signers = re.findall(r"^Signer #[0-9]+ certificate SHA-256 digest: ([0-9a-f]{64})$", cert, re.M)
        require(signers == [SIGNER], "Ozon signing certificate did not match")
    aapt = tools / ("aapt2.exe" if os.name == "nt" else "aapt2")
    info = tool_output(aapt, "dump", "badging", apk)
    match = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']+)'", info, re.M)
    require(match and match[1] == PACKAGE, "Wrong package")
    require(re.search(r"^(?:minSdkVersion|sdkVersion):'26'$", info, re.M),
            "Minimum SDK changed, review Compatibility")
    require(" split='" not in info.splitlines()[0], "Expected a full APK")
    return details(match[3], match[2])


def check_catalog(catalog, candidate):
    patches = catalog["patches"]
    require(sorted(entry["name"] for entry in patches) == sorted(PATCHES), "Unexpected patch list")
    for entry in patches:
        app, = entry["compatiblePackages"]
        target, = app["targets"]
        require(app["packageName"] == PACKAGE and app["apkFileType"] == "APK"
                and target["version"] == candidate[0] and target["minSdk"] == 26
                and target["isExperimental"] is False
                and set(target["versionCodes"].values()) == {candidate[1]},
                f"Incompatible Manager metadata for {entry['name']}")


def check_report(report, version):
    require(report.get("success") is True and report.get("packageName") == PACKAGE
            and report.get("packageVersion") == version and report.get("failedPatches") == []
            and sorted(report.get("appliedPatches", [])) == sorted(PATCHES),
            "Expected all six Ozon patches exactly once and no failures")
    steps = report.get("stepResults", [])
    require(all(step.get("success") is True for step in steps)
            and {step.get("step") for step in steps} >= {"PATCHING", "REBUILDING"},
            "Patching or rebuilding incomplete")


def android_bundle(directory):
    # generatePatchesList also builds the sources and Javadoc archives.
    bundles = [p for p in directory.glob("patches-*.mpp")
               if not p.stem.endswith(("-sources", "-javadoc"))]
    require(len(bundles) == 1, f"Expected one Android MPP, found {[p.name for p in bundles]}")
    return bundles[0]


def validate(apk, tools, desktop, bundle, work, candidate):
    require(digest(desktop) == DESKTOP_SHA256, "Morphe Desktop SHA-256 did not match")
    with zipfile.ZipFile(bundle) as archive:
        require(not archive.testzip() and {"classes.dex", "extensions/layout.mpe"} <= set(archive.namelist()),
                "Incomplete MPP")
    patched, report = work / "patched.apk", work / "result.json"
    require(not patched.exists() and not report.exists(), "Use a fresh work directory")
    subprocess.run(["java", "-Xmx5g", "-jar", desktop, "patch", "--validate", "--unsigned",
                    "-p", bundle, "-o", patched, "-r", report, apk], check=True, timeout=600)
    check_report(json.loads(report.read_text(encoding="utf-8")), candidate[0])
    require(inspect_apk(patched, tools, False) == candidate, "Rebuilt APK metadata changed")
    with zipfile.ZipFile(patched) as archive:
        require(not archive.testzip() and {"AndroidManifest.xml", "classes.dex"} <= set(archive.namelist()),
                "Rebuilt APK is incomplete")
        require(any(b"Llocal/ozon/FeedLayout;" in archive.read(name)
                    for name in archive.namelist() if re.fullmatch(r"classes[0-9]*\.dex", name)),
                "Missing feed extension in rebuilt APK")
    summary("All six patches passed Morphe --validate. Rebuilt APK verified. No device UI test.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["probe", "validate", "stage"])
    parser.add_argument("--version")
    parser.add_argument("--code")
    opts = parser.parse_args()
    old = current()
    if opts.action == "stage":
        candidate = details(opts.version, opts.code)
        require(newer(old, candidate), "Already on this version")
        TARGET.write_text(render(*candidate), encoding="utf-8")
        return

    work = Path(os.environ["RUNNER_TEMP"]) / "ozon"
    tools = Path(os.environ["OZON_BUILD_TOOLS"])
    apk = work / "stock.apk"
    candidate = inspect_apk(apk, tools, True)
    version, code = candidate
    if opts.action == "probe":
        update = newer(old, candidate)
        sha = digest(apk)
        summary(f"Verified Ozon {version} ({code}). Current target {old[0]} ({old[1]}). "
                f"New build: {update}. APK SHA-256: {sha}")
        if update:
            TARGET.write_text(render(*candidate), encoding="utf-8")
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
            print(f"update={str(update).lower()}\nversion={version}\ncode={code}\nsha256={sha}", file=out)
    else:
        require(old == candidate and digest(apk) == os.environ["OZON_SHA256"], "Candidate changed")
        check_catalog(json.loads(Path("patches-list.json").read_text(encoding="utf-8")), candidate)
        bundle = android_bundle(Path("patches/build/libs"))
        validate(apk, tools, work / "desktop.jar", bundle, work, candidate)


if __name__ == "__main__":
    main()
