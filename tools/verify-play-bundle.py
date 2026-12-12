"""Validate the unsigned Play variant and record its identity for offline signing."""
import argparse
import hashlib
from pathlib import Path
import subprocess
from xml.etree import ElementTree
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"

def require(condition, message):
    if not condition:
        raise SystemExit(message)

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("bundle", type=Path)
    parser.add_argument("bundletool", type=Path)
    args = parser.parse_args()
    command = ["java", "-jar", str(args.bundletool)]
    bundle = f"--bundle={args.bundle}"
    subprocess.run([*command, "validate", bundle], check=True)
    xml = subprocess.check_output([*command, "dump", "manifest", "--module=base", bundle])
    manifest = ElementTree.fromstring(xml)
    version = dict(line.split("=", 1) for line in (ROOT / "version.properties").read_text().splitlines() if "=" in line)
    require(manifest.get("package") == "com.nth.desktop3d", "Unexpected package")
    for attr in ("versionName", "versionCode"):
        require(manifest.get(ANDROID + attr) == version[attr], f"Unexpected {attr}")
    application = manifest.find("application")
    require(application is not None, "No base application")
    for attr in ("debuggable", "testOnly"):
        require(application.get(ANDROID + attr, "false") == "false", f"Release declares {attr}")
    sdk = manifest.find("uses-sdk")
    require(sdk is not None, "Missing SDK declaration")
    permissions = sorted(node.attrib[ANDROID + "name"] for node in manifest.findall("uses-permission"))
    with ZipFile(args.bundle) as archive:
        names = archive.namelist()
        signatures = [n for n in names if n.upper().startswith("META-INF/") and n.upper().endswith((".SF", ".RSA", ".DSA", ".EC"))]
        require(not signatures, "Signing input already contains a JAR signature")
        for license_file in (ROOT / "docs/licenses").glob("*.txt"):
            require(archive.read(f"base/assets/{license_file.name}") == license_file.read_bytes(),
                    f"Bundled legal text differs: {license_file.name}")
        native = [n for n in names if n.endswith(".so")]
    print(f"Package {manifest.get('package')}, version {version['versionName']} ({version['versionCode']})")
    print(f"Minimum SDK {sdk.get(ANDROID+'minSdkVersion')}, target SDK {sdk.get(ANDROID+'targetSdkVersion')}")
    print("Permissions:", ", ".join(permissions))
    print("Native libraries:", ", ".join(native) if native else "none")
    print(f"{hashlib.sha256(args.bundle.read_bytes()).hexdigest()}  {args.bundle.name}")

if __name__ == "__main__":
    main()
