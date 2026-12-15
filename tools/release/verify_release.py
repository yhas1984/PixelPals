#!/usr/bin/env python3
"""Verify PixelPals release metadata and signed AAB/APK artifacts.

Checks performed:
  - app/build.gradle.kts versionCode/versionName match README and CHANGELOG;
  - AAB: ZIP integrity, single JAR signature block, jarsigner verification,
    signer certificate fingerprint, DEX size vs Play 10 MB threshold, R8 mapping,
    and (when bundletool is available) manifest package/version/debuggable/BILLING;
  - APK: aapt2 badging (package/version/SDK/debuggable/BILLING), apksigner
    verification and certificate fingerprint, DEX size.

It never reads or prints signing passwords or the Play billing public key.
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
GRADLE = ROOT / "app" / "build.gradle.kts"
README = ROOT / "README.md"
CHANGELOG = ROOT / "CHANGELOG.md"

# Upload-key certificate used for the 2.6.2 AAB (CN=YmiyDev). Public information;
# override with --expected-cert-sha256 if the upload key changes.
DEFAULT_EXPECTED_CERT_SHA256 = (
    "83f35ea0c25d3e65f6aa2fa9fe03744b4a94e5a4cb4b6aa37722320b6af1b2a9"
)
DEX_THRESHOLD_BYTES = 10_000_000  # Play: apps with > 10 MB of DEX code must meet R8 coverage
BUNDLE_MAPPING = "BUNDLE-METADATA/com.android.tools.build.obfuscation/proguard.map"


class VerifyError(RuntimeError):
    pass


def run(cmd: list[str], *, check: bool = True, **kwargs) -> subprocess.CompletedProcess[str]:
    proc = subprocess.run(cmd, text=True, capture_output=True, **kwargs)
    if check and proc.returncode != 0:
        raise VerifyError(
            f"command failed ({proc.returncode}): {' '.join(cmd)}\n"
            f"{proc.stdout}\n{proc.stderr}".strip()
        )
    return proc


def normalize_fingerprint(value: str) -> str:
    return re.sub(r"[^0-9a-f]", "", value.lower())


def read_repo_version() -> tuple[int, str, str]:
    text = GRADLE.read_text(encoding="utf-8")
    code_match = re.search(r"(?m)^\s*versionCode\s*=\s*(\d+)\s*$", text)
    name_match = re.search(r'(?m)^\s*versionName\s*=\s*"([^"]+)"\s*$', text)
    app_match = re.search(r'(?m)^\s*applicationId\s*=\s*"([^"]+)"', text)
    if not code_match or not name_match or not app_match:
        raise VerifyError("Could not read version/applicationId from app/build.gradle.kts")
    return int(code_match.group(1)), name_match.group(1), app_match.group(1)


def check_repo(expected_code: int | None = None, expected_name: str | None = None) -> tuple[int, str, str]:
    code, name, app_id = read_repo_version()
    if expected_code is not None and code != expected_code:
        raise VerifyError(f"versionCode is {code}, expected {expected_code}")
    if expected_name is not None and name != expected_name:
        raise VerifyError(f"versionName is {name}, expected {expected_name}")
    readme = README.read_text(encoding="utf-8")
    for label in ("versionName", "versionCode"):
        pattern = rf"- `{label}`: `{re.escape(name if label == 'versionName' else str(code))}`"
        if len(re.findall(pattern, readme)) < 2:
            raise VerifyError(f"README.md must document {label} {name if label == 'versionName' else code} in ES and EN sections")
    changelog = CHANGELOG.read_text(encoding="utf-8")
    if not re.search(rf"(?m)^## \[{re.escape(name)}\]", changelog):
        raise VerifyError(f"CHANGELOG.md has no `## [{name}]` section")
    print(f"Repo version: {name} ({code}), package {app_id}")
    return code, name, app_id


def find_tool(*relative_globs: str) -> str | None:
    for pattern in relative_globs:
        env = os.environ.get(pattern) if pattern.isupper() else None
        if env and Path(env).exists():
            return env
    roots = [os.environ.get("ANDROID_HOME"), os.environ.get("ANDROID_SDK_ROOT")]
    for root in roots:
        if not root:
            continue
        build_tools = Path(root) / "build-tools"
        if not build_tools.is_dir():
            continue
        for version_dir in sorted(build_tools.iterdir(), reverse=True):
            for pattern in relative_globs:
                candidate = version_dir / pattern
                if candidate.exists():
                    return str(candidate)
    for name in relative_globs:
        found = shutil.which(name)
        if found:
            return found
    return None


def find_bundletool(explicit: str | None) -> list[str] | None:
    candidates = [explicit, os.environ.get("BUNDLETOOL_JAR")]
    for candidate in candidates:
        if candidate and Path(candidate).is_file():
            return ["java", "-jar", candidate]
    found = shutil.which("bundletool")
    return [found] if found else None


def cert_fingerprint_from_keytool(artifact: Path) -> str:
    proc = run([
        "keytool", "-J-Duser.language=en", "-J-Duser.country=US",
        "-printcert", "-jarfile", str(artifact),
    ])
    match = re.search(r"SHA-?256:\s*([0-9A-Fa-f:]+)", proc.stdout)
    if not match:
        raise VerifyError("Could not read signer SHA-256 from keytool output")
    return normalize_fingerprint(match.group(1))


def verify_jar_signature(artifact: Path, expected_cert: str, allow_any_cert: bool) -> str:
    with zipfile.ZipFile(artifact) as archive:
        names = archive.namelist()
        signature_files = [n for n in names if re.fullmatch(r"META-INF/[^/]+\.SF", n, re.I)]
        blocks = [n for n in names if re.fullmatch(r"META-INF/[^/]+\.(?:RSA|EC|DSA)", n, re.I)]
    if len(signature_files) != 1 or len(blocks) != 1:
        raise VerifyError(f"Expected exactly one JAR signature block, found SF={signature_files} blocks={blocks}")
    proc = run([
        "jarsigner", "-J-Duser.language=en", "-J-Duser.country=US",
        "-verify", str(artifact),
    ])
    output = proc.stdout + proc.stderr
    if "jar verified." not in output:
        raise VerifyError(f"jarsigner did not verify {artifact}:\n{output}")
    if "unsigned entries" in output.lower():
        raise VerifyError(f"jarsigner reports unsigned entries in {artifact}")
    fingerprint = cert_fingerprint_from_keytool(artifact)
    if not allow_any_cert and normalize_fingerprint(expected_cert) != fingerprint:
        raise VerifyError(
            "Signer certificate does not match the expected upload key.\n"
            f"  expected: {normalize_fingerprint(expected_cert)}\n"
            f"  actual:   {fingerprint}"
        )
    # Self-signed upload keys and missing JAR timestamps are normal; Play validates
    # the upload certificate against the registered upload key.
    print(f"Signature: jar verified; one signer; SHA-256 {fingerprint}")
    return fingerprint


def dex_summary(archive: zipfile.ZipFile, location: str) -> tuple[list[str], int]:
    pattern = re.compile(rf"^{re.escape(location)}classes\d*\.dex$")
    dex_names = sorted(info.filename for info in archive.infolist() if pattern.match(info.filename))
    total = sum(archive.getinfo(name).file_size for name in dex_names)
    if not dex_names:
        raise VerifyError(f"No DEX entries found under {location or 'APK root'}")
    print(f"DEX: {len(dex_names)} file(s), {total / 1_000_000:.2f} MB uncompressed")
    if total <= DEX_THRESHOLD_BYTES:
        print("DEX requirement: not applicable (<= 10 MB); Play DEX optimization threshold starts above 10 MB")
    else:
        print("DEX requirement: applies (> 10 MB); verify >= 25% optimization/shrinking/obfuscation in Play Console")
    return dex_names, total


def check_mapping(archive: zipfile.ZipFile) -> None:
    if BUNDLE_MAPPING not in archive.namelist():
        raise VerifyError("AAB has no R8 mapping (BUNDLE-METADATA proguard.map); release must be built with R8")
    mapping = archive.read(BUNDLE_MAPPING).decode("utf-8", errors="replace")
    if "# compiler: R8" not in mapping[:2000]:
        raise VerifyError("BUNDLE-METADATA proguard.map is not an R8 mapping")
    version_match = re.search(r"(?m)^# compiler_version:\s*(.+)$", mapping[:2000])
    version = version_match.group(1).strip() if version_match else "unknown"
    print(f"R8: mapping present (version {version})")


def manifest_from_aab(aab: Path, bundletool: list[str]) -> None:
    proc = run(bundletool + ["dump", "manifest", f"--bundle={aab}", "--module=base"])
    import xml.etree.ElementTree as ET
    root = ET.fromstring(proc.stdout)
    ns = "{http://schemas.android.com/apk/res/android}"
    package = root.get("package")
    version_name = root.get(ns + "versionName")
    version_code = root.get(ns + "versionCode")
    uses_sdk = root.find("uses-sdk")
    min_sdk = uses_sdk.get(ns + "minSdkVersion") if uses_sdk is not None else None
    target_sdk = uses_sdk.get(ns + "targetSdkVersion") if uses_sdk is not None else None
    app = root.find("application")
    debuggable = app.get(ns + "debuggable", "false") if app is not None else "false"
    permissions = {node.get(ns + "name") for node in root.findall("uses-permission")}
    code, name, app_id = read_repo_version()
    problems = []
    if package != app_id:
        problems.append(f"package {package} != {app_id}")
    if version_name != name or str(version_code) != str(code):
        problems.append(f"manifest version {version_name}/{version_code} != {name}/{code}")
    if debuggable != "false":
        problems.append("manifest has debuggable=true")
    if target_sdk is None or int(target_sdk) < 36:
        problems.append(f"targetSdk {target_sdk} < 36")
    if "com.android.vending.BILLING" not in permissions:
        problems.append("com.android.vending.BILLING permission missing")
    if problems:
        raise VerifyError("AAB manifest check failed: " + "; ".join(problems))
    print(f"Manifest: {package} {version_name} ({version_code}), minSdk {min_sdk}, targetSdk {target_sdk}, debuggable=false, BILLING present")


def check_aab(path: Path, *, expected_cert: str, allow_any_cert: bool, bundletool: list[str] | None) -> None:
    if not path.is_file():
        raise VerifyError(f"AAB not found: {path}")
    with zipfile.ZipFile(path) as archive:
        bad = archive.testzip()
        if bad is not None:
            raise VerifyError(f"AAB ZIP CRC failed for {bad}")
        names = archive.namelist()
        if len(names) != len(set(names)):
            raise VerifyError("AAB contains duplicate entries")
        verify_jar_signature(path, expected_cert, allow_any_cert)
        dex_summary(archive, "base/dex/")
        check_mapping(archive)
    if bundletool:
        manifest_from_aab(path, bundletool)
    else:
        print("Manifest: skipped (pass --bundletool or set BUNDLETOOL_JAR to check package/version/debuggable)")
    digest = __import__("hashlib").sha256(path.read_bytes()).hexdigest()
    print(f"AAB: {path.name}, {path.stat().st_size / 1e6:.2f} MB, SHA-256 {digest}")


def check_apk(path: Path, *, expected_cert: str, allow_any_cert: bool) -> None:
    if not path.is_file():
        raise VerifyError(f"APK not found: {path}")
    aapt2 = find_tool("aapt2")
    apksigner = find_tool("apksigner")
    if not aapt2 or not apksigner:
        raise VerifyError("aapt2 and apksigner are required for APK checks (ANDROID_HOME/build-tools)")
    badging = run([aapt2, "dump", "badging", str(path)]).stdout
    package_match = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", badging, re.M)
    if not package_match:
        raise VerifyError("Could not parse package/version from aapt2 badging")
    package, version_code, version_name = package_match.groups()
    code, name, app_id = read_repo_version()
    min_match = re.search(r"^(?:sdkVersion|minSdkVersion):'(\d+)'", badging, re.M)
    target_match = re.search(r"^targetSdkVersion:'(\d+)'", badging, re.M)
    permissions = set(re.findall(r"^uses-permission: name='([^']+)'", badging, re.M))
    problems = []
    if package != app_id:
        problems.append(f"package {package} != {app_id}")
    if version_name != name or version_code != str(code):
        problems.append(f"APK version {version_name}/{version_code} != {name}/{code}")
    if "application-debuggable" in badging:
        problems.append("APK is debuggable")
    if not target_match or int(target_match.group(1)) < 36:
        problems.append(f"targetSdk {target_match.group(1) if target_match else None} < 36")
    if "com.android.vending.BILLING" not in permissions:
        problems.append("com.android.vending.BILLING permission missing")
    if problems:
        raise VerifyError("APK manifest check failed: " + "; ".join(problems))
    print(f"APK manifest: {package} {version_name} ({version_code}), minSdk {min_match.group(1) if min_match else None}, targetSdk {target_match.group(1)}, debuggable=false, BILLING present")
    signer = run([apksigner, "verify", "--print-certs", str(path)])
    match = re.search(r"certificate SHA-256 digest:\s*([0-9a-fA-F]+)", signer.stdout)
    if not match:
        raise VerifyError("Could not read APK signer SHA-256 from apksigner")
    fingerprint = normalize_fingerprint(match.group(1))
    if not allow_any_cert and normalize_fingerprint(expected_cert) != fingerprint:
        raise VerifyError(f"APK signer certificate mismatch: expected {normalize_fingerprint(expected_cert)}, got {fingerprint}")
    print(f"APK signature: apksigner verified; SHA-256 {fingerprint}")
    with zipfile.ZipFile(path) as archive:
        bad = archive.testzip()
        if bad is not None:
            raise VerifyError(f"APK ZIP CRC failed for {bad}")
        dex_names, total = dex_summary(archive, "")
        if total > DEX_THRESHOLD_BYTES:
            print("Note: APK DEX > 10 MB; verify R8 coverage in the AAB/Play Console")
    print(f"APK: {path.name}, {path.stat().st_size / 1e6:.2f} MB")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--repo-only", action="store_true", help="only check version consistency in repo files")
    parser.add_argument("--aab", type=Path, help="release AAB to verify")
    parser.add_argument("--apk", type=Path, help="release APK to verify")
    parser.add_argument("--bundletool", help="path to bundletool jar (or set BUNDLETOOL_JAR)")
    parser.add_argument("--expected-cert-sha256", default=DEFAULT_EXPECTED_CERT_SHA256)
    parser.add_argument("--allow-any-cert", action="store_true", help="skip upload-key match (CI temp key)")
    args = parser.parse_args()

    try:
        check_repo()
        if args.repo_only:
            print("Repository release metadata: OK")
            return 0
        if not args.aab and not args.apk:
            parser.error("pass --repo-only, --aab and/or --apk")
        bundletool = find_bundletool(args.bundletool) if args.aab else None
        if args.aab:
            check_aab(args.aab, expected_cert=args.expected_cert_sha256, allow_any_cert=args.allow_any_cert, bundletool=bundletool)
        if args.apk:
            check_apk(args.apk, expected_cert=args.expected_cert_sha256, allow_any_cert=args.allow_any_cert)
        print("Release verification passed.")
        return 0
    except VerifyError as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
