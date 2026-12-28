"""Check the installed identity, permission set and listener boundary of a compiled APK."""
import argparse
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as xml

sdk = Path(os.environ.get("ANDROID_HOME", ""))
analyzer = sdk / "cmdline-tools/latest/bin/apkanalyzer"
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("apk", nargs="?", default="app/build/outputs/apk/debug/app-debug.apk")
parser.add_argument("--release", action="store_true", help="require a non-debug, shareable build")
args = parser.parse_args()
manifest = xml.fromstring(subprocess.check_output([
    str(analyzer) if analyzer.exists() else "apkanalyzer", "manifest", "print", args.apk
]))
ns = "{http://schemas.android.com/apk/res/android}"
package = manifest.get("package")
if package not in {"np.kharcha", "np.kharcha.app"} or (args.release and package != "np.kharcha.app"):
    sys.exit("Wrong application ID for this build")
release = package == "np.kharcha.app"
allowed = {
    "android.permission.USE_BIOMETRIC",
    "android.permission.USE_FINGERPRINT",
    package + ".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
requested = {node.get(ns + "name") for node in manifest if node.tag.startswith("uses-permission")}
if requested - allowed:
    sys.exit(f"Unexpected permissions: {requested - allowed}")
app = manifest.find("application")
if app is None or app.get(ns + "allowBackup") != "false" or app.get(ns + "usesCleartextTraffic") != "false":
    sys.exit("Backup and cleartext traffic must be disabled")
if release:
    if any(app.get(ns + flag, "false") != "false" for flag in ("debuggable", "testOnly")):
        sys.exit("Release APK is debuggable or test-only")
    if manifest.find("instrumentation") is not None:
        sys.exit("Release APK contains instrumentation")
    launches = [activity for activity in app.findall("activity")
                if activity.get(ns + "name") == "np.kharcha.MainActivity" and activity.get(ns + "exported") == "true"]
    if len(launches) != 1 or not any(
        intent.find(f"action[@{ns}name='android.intent.action.MAIN']") is not None and
        intent.find(f"category[@{ns}name='android.intent.category.LAUNCHER']") is not None
        for intent in launches[0].findall("intent-filter")
    ):
        sys.exit("Missing launchable activity")
    for component in app:
        if component.get(ns + "exported") != "true":
            continue
        if component.tag == "activity" and component.get(ns + "name") == "np.kharcha.MainActivity":
            continue
        if (component.tag == "receiver" and
                component.get(ns + "name") == "androidx.profileinstaller.ProfileInstallReceiver" and
                component.get(ns + "permission") == "android.permission.DUMP"):
            continue
        sys.exit("Unexpected exported component in the release APK")
services = [node for node in app.findall("service") if node.get(ns + "name") == "np.kharcha.CaptureService"]
if len(services) != 1 or services[0].get(ns + "exported") != "false" or (
    services[0].get(ns + "permission") != "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
):
    sys.exit("Notification listener incorrectly exposed")
listener_actions = [action.get(ns + "name") for action in services[0].findall("intent-filter/action")]
if listener_actions != ["android.service.notification.NotificationListenerService"]:
    sys.exit("Unexpected notification listener actions")
queries = manifest.findall("queries/*")
packages = {node.get(ns + "name") for node in queries
            if node.tag == "package" and len(node) == 0 and len(node.attrib) == 1}
if packages != {"com.f1soft.esewa", "com.f1soft.nicasiamobilebanking"} or len(queries) != 4:
    sys.exit("Unexpected package visibility")
expected_queries = {
    "android.provider.Telephony.SMS_DELIVER": None,
    "android.intent.action.SENDTO": "smsto",
}
for intent in (node for node in queries if node.tag == "intent"):
    actions = intent.findall("action")
    if intent.attrib or len(actions) != 1 or any(len(child) for child in intent):
        sys.exit("Invalid messaging app query")
    action = actions[0].get(ns + "name")
    if action not in expected_queries or len(actions[0].attrib) != 1:
        sys.exit("Unexpected messaging action")
    scheme = expected_queries.pop(action)
    data = intent.findall("data")
    if len(intent) != 1 + len(data) or [node.attrib for node in data] != (
        [] if scheme is None else [{ns + "scheme": scheme}]
    ):
        sys.exit("Unexpected messaging query scope")
if expected_queries:
    sys.exit("Unexpected app query for the default messaging app")
if any(action.get(ns + "name", "").startswith("android.provider.Telephony.")
       for action in app.findall(".//action")):
    sys.exit("Unexpected telephony component")
print("APK manifest verified", package, sorted(requested))
