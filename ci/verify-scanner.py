"""Fail closed if the installable manual edition acquires extra capabilities."""
import subprocess
import sys
import xml.etree.ElementTree as ET
from zipfile import ZipFile

ANDROID = "{http://schemas.android.com/apk/res/android}"


def verify(apk):
    xml = subprocess.check_output(["apkanalyzer", "manifest", "print", apk])
    manifest = ET.fromstring(xml)
    if manifest.get("package") != "org.local.shield.manual":
        raise ValueError("Wrong APK edition")
    if any(node.tag.startswith("uses-permission") for node in manifest):
        raise ValueError("The manual scanner must not request permissions")
    app = manifest.find("application")
    if app.get(ANDROID + "debuggable", "false") != "false":
        raise ValueError("The preview must not be debuggable")
    if any(app.find(tag) is not None for tag in ["service", "receiver", "provider"]):
        raise ValueError("Unexpected background component")
    activities = app.findall("activity")
    if len(activities) != 1 or "android.intent.action.SEND" not in xml.decode():
        raise ValueError("Missing share activity")
    with ZipFile(apk) as archive:
        dex = [name for name in archive.namelist() if name.startswith("classes") and name.endswith(".dex")]
        if not dex:
            raise ValueError("No compiled classes")
        for name in dex:
            code = archive.read(name)
            for symbol in (b"NotificationListenerService", b"org/local/shield/Guard;",
                           b"org/local/shield/Alerts;", b"BIND_NOTIFICATION_LISTENER_SERVICE"):
                if symbol in code:
                    raise ValueError("Monitoring code present in " + name)
        for asset in ["assets/features.tsv", "assets/guard.onnx.b64"]:
            if not archive.read(asset):
                raise ValueError("Missing detector asset")
    print("Scanner verified: no permission requests, no services, no listener, offline model included.")


if __name__ == "__main__":
    verify(sys.argv[1])
