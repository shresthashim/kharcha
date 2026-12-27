"""Reject unexpected permissions or a widened listener boundary in a compiled APK."""
import os
from pathlib import Path
import subprocess
import sys
import xml.etree.ElementTree as xml

sdk = Path(os.environ.get("ANDROID_HOME", ""))
analyzer = sdk / "cmdline-tools/latest/bin/apkanalyzer"
apk = sys.argv[1] if len(sys.argv) > 1 else "app/build/outputs/apk/debug/app-debug.apk"
manifest = xml.fromstring(subprocess.check_output([
    str(analyzer) if analyzer.exists() else "apkanalyzer", "manifest", "print", apk
]))
ns = "{http://schemas.android.com/apk/res/android}"
allowed = {
    "android.permission.USE_BIOMETRIC",
    "android.permission.USE_FINGERPRINT",
    "np.kharcha.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}
requested = {node.get(ns + "name") for node in manifest if node.tag.startswith("uses-permission")}
if requested - allowed:
    sys.exit(f"Unexpected permissions: {requested - allowed}")
app = manifest.find("application")
if app is None or app.get(ns + "allowBackup") != "false" or app.get(ns + "usesCleartextTraffic") != "false":
    sys.exit("Backup and cleartext traffic must be disabled")
services = [node for node in app.findall("service") if node.get(ns + "name") == "np.kharcha.CaptureService"]
if len(services) != 1 or services[0].get(ns + "exported") != "false" or (
    services[0].get(ns + "permission") != "android.permission.BIND_NOTIFICATION_LISTENER_SERVICE"
):
    sys.exit("Notification listener incorrectly exposed")
packages = {node.get(ns + "name") for node in manifest.findall("queries/package")}
if packages != {"com.f1soft.esewa", "com.f1soft.nicasiamobilebanking"}:
    sys.exit("Unexpected package visibility")
print("APK manifest verified", sorted(requested))
