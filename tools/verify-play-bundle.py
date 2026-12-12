"""Validate the unsigned Play variant and record its identity for offline signing."""
import argparse
import hashlib
from html.parser import HTMLParser
from pathlib import Path
import subprocess
from xml.etree import ElementTree
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
ANDROID = "{http://schemas.android.com/apk/res/android}"
PERMISSIONS = {
    "android.permission.ACCESS_COARSE_LOCATION", "android.permission.BIND_APPWIDGET",
    "android.permission.INTERNET", "android.permission.READ_CALENDAR",
    "android.permission.REQUEST_DELETE_PACKAGES",
}
LEGAL_FILES = {"Launcher3-APACHE-2.0.txt", "NOTICE.txt", "NTH-LICENSE.txt", "PRIVACY.txt", "THIRD-PARTY.txt"}

def require(condition, message):
    if not condition:
        raise SystemExit(message)

class PolicyText(HTMLParser):
    """Compare the headings and paragraphs, including text inside links."""
    def __init__(self):
        super().__init__()
        self.parts = []
        self.active = False

    def handle_starttag(self, tag, attrs):
        if tag in {"h1", "h2", "p"}:
            self.active = True
            self.parts.append(" ")

    def handle_data(self, data):
        if self.active:
            self.parts.append(data)

    def handle_endtag(self, tag):
        if tag in {"h1", "h2", "p"}:
            self.active = False

def verify_policy(html, offline):
    policy = PolicyText()
    policy.feed(html)
    policy.close()
    expected = " ".join(line.removeprefix("## ") for line in offline.splitlines())
    require(expected.strip() and "".join(policy.parts).split() == expected.split(),
            "Web privacy policy differs from offline text")

def verify_access(manifest):
    app = manifest.find("application")
    require(app is not None, "No base application")
    require(app.get(ANDROID+"allowBackup") == "false", "Unexpected automatic backup setting")
    require(app.get(ANDROID+"usesCleartextTraffic", "false") == "false", "Cleartext traffic enabled")
    for attr in ("debuggable", "testOnly"):
        require(app.get(ANDROID+attr, "false") == "false", f"Release declares {attr}")
    sdk = manifest.find("uses-sdk")
    require(sdk is not None and sdk.get(ANDROID+"minSdkVersion") == "26"
            and int(sdk.get(ANDROID+"targetSdkVersion", "0")) >= 36, "Review SDK versions")
    permissions = {node.get(ANDROID+"name") for node in manifest if node.tag.startswith("uses-permission")}
    require(permissions == PERMISSIONS, f"Review permission changes: {permissions ^ PERMISSIONS}")
    exported = {(node.tag, node.get(ANDROID+"name")):node.get(ANDROID+"permission")
                for node in app if node.get(ANDROID+"exported") == "true"}
    require(exported == {
        ("activity", "com.nth.desktop3d.MainActivity"): None,
        ("service", "com.nth.desktop3d.GestureAccess"): "android.permission.BIND_ACCESSIBILITY_SERVICE",
        ("service", "com.nth.desktop3d.MediaAccess"): "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE",
    }, f"Review exported components and binding permissions: {exported}")
    return sdk, sorted(permissions)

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
    sdk, permissions = verify_access(manifest)
    legal = ROOT / "docs/licenses"
    require(LEGAL_FILES <= {p.name for p in legal.glob("*.txt")}, "Missing legal text in source")
    verify_policy((ROOT / "docs/privacy.html").read_text(encoding="utf-8"),
                  (legal / "PRIVACY.txt").read_text(encoding="utf-8"))
    with ZipFile(args.bundle) as archive:
        names = archive.namelist()
        require(len(set(names)) == len(names) and archive.testzip() is None, "Duplicate or corrupt bundle entries")
        signatures = [n for n in names if n.upper().startswith("META-INF/") and n.upper().endswith((".SF", ".RSA", ".DSA", ".EC"))]
        require(not signatures, "Signing input already contains a JAR signature")
        for license_file in legal.glob("*.txt"):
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
