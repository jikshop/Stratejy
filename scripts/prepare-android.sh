#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APP="${ANDROID_MAIN_SRC:-$ROOT/android/app/src/main}"
PKG="$APP/java/ir/azmoonyar/daftarchestrategy"
MANIFEST="$APP/AndroidManifest.xml"

if [[ ! -f "$MANIFEST" ]]; then
    echo "ERROR: AndroidManifest.xml not found: $MANIFEST"
    exit 1
fi

mkdir -p "$PKG"

cp "$ROOT"/android-native/src/main/java/ir/azmoonyar/daftarchestrategy/*.java "$PKG/"

python3 - "$MANIFEST" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

manifest = Path(sys.argv[1])

ANDROID = "http://schemas.android.com/apk/res/android"
ET.register_namespace("android", ANDROID)

def A(name):
    return f"{{{ANDROID}}}{name}"

parser = ET.XMLParser(
    target=ET.TreeBuilder(insert_comments=True)
)
tree = ET.parse(manifest, parser)
root = tree.getroot()

if root.tag != "manifest":
    raise SystemExit("ERROR: Invalid manifest root")

app = root.find("application")
if app is None:
    raise SystemExit("ERROR: application element not found")

# Add each permission independently.
required_permissions = [
    "android.permission.INTERNET",
    "android.permission.SYSTEM_ALERT_WINDOW",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.RECEIVE_BOOT_COMPLETED",
]

existing = {
    e.get(A("name"))
    for e in root.findall("uses-permission")
}

for permission in required_permissions:
    if permission not in existing:
        ET.SubElement(
            root,
            "uses-permission",
            {A("name"): permission}
        )
        print("Added permission:", permission)

# Normalize permission placement before application.
permissions = [
    e for e in list(root)
    if isinstance(e.tag, str)
    and e.tag == "uses-permission"
]

for element in permissions:
    root.remove(element)

app_index = list(root).index(app)
for offset, element in enumerate(permissions):
    root.insert(app_index + offset, element)

def find_component(tag, name):
    for element in app.findall(tag):
        if element.get(A("name")) == name:
            return element
    return None

# Overlay foreground service.
service_name = (
    "ir.azmoonyar.daftarchestrategy.RahbordOverlayService"
)
service = find_component("service", service_name)

if service is None:
    service = ET.SubElement(app, "service")
    print("Added overlay service")

service.set(A("name"), service_name)
service.set(A("enabled"), "true")
service.set(A("exported"), "false")
service.set(A("foregroundServiceType"), "specialUse")

property_name = "android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
prop = None

for element in service.findall("property"):
    if element.get(A("name")) == property_name:
        prop = element
        break

if prop is None:
    prop = ET.SubElement(service, "property")
    print("Added foreground service property")

prop.set(A("name"), property_name)
prop.set(
    A("value"),
    "User-enabled floating progress companion for an active personal workflow"
)

# Reminder receiver.
reminder_name = (
    "ir.azmoonyar.daftarchestrategy.RahbordReminderReceiver"
)
reminder = find_component("receiver", reminder_name)

if reminder is None:
    reminder = ET.SubElement(app, "receiver")
    print("Added reminder receiver")

reminder.set(A("name"), reminder_name)
reminder.set(A("enabled"), "true")
reminder.set(A("exported"), "false")

# Boot receiver.
boot_name = (
    "ir.azmoonyar.daftarchestrategy.RahbordBootReceiver"
)
boot = find_component("receiver", boot_name)

if boot is None:
    boot = ET.SubElement(app, "receiver")
    print("Added boot receiver")

boot.set(A("name"), boot_name)
boot.set(A("enabled"), "true")
boot.set(A("exported"), "true")

# Ensure BOOT_COMPLETED action exists exactly once.
intent_filter = None

for filt in boot.findall("intent-filter"):
    for action in filt.findall("action"):
        if action.get(A("name")) == "android.intent.action.BOOT_COMPLETED":
            intent_filter = filt
            break
    if intent_filter is not None:
        break

if intent_filter is None:
    intent_filter = ET.SubElement(boot, "intent-filter")
    ET.SubElement(
        intent_filter,
        "action",
        {A("name"): "android.intent.action.BOOT_COMPLETED"}
    )
    print("Added BOOT_COMPLETED intent filter")

# Format and write.
ET.indent(tree, space="    ")
tree.write(
    manifest,
    encoding="utf-8",
    xml_declaration=True
)

# Verify the generated XML.
ET.parse(manifest)
print("Manifest XML validated successfully.")
PY

echo "Android native sources and manifest prepared."
