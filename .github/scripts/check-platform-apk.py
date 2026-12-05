"""Ensure the platform channel physically excludes custom updater and report implementation."""
import os
from pathlib import Path
import subprocess
import sys
import zipfile

apk = sys.argv[1]
aapt = str(Path(os.environ["ANDROID_HOME"]) / "build-tools/37.0.0/aapt")
manifest = subprocess.check_output([aapt, "dump", "xmltree", apk, "AndroidManifest.xml"], text=True)
for forbidden in ("android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.RECEIVE_BOOT_COMPLETED",
                  "com.gexor.runtime.ReportJob", "com.gexor.runtime.updates"):
    assert forbidden not in manifest, f"Unexpected development manifest entry: {forbidden}"
with zipfile.ZipFile(apk) as archive:
    dex = b"".join(archive.read(name) for name in archive.namelist() if name.startswith("classes") and name.endswith(".dex"))
    assert dex, "No DEX code found"
    for forbidden in (b"Lcom/gexor/runtime/ReportSync;", b"Lcom/gexor/runtime/ReportJob;",
                      b"Lcom/gexor/runtime/EventQueue;", b"Lcom/gexor/runtime/updates/AppUpdates;",
                      b"Lcom/gexor/runtime/ui/screens/TestReportKt;", b"gexor.report.v1",
                      b"report-credential", b"GEXOR-CGDS"):
        assert forbidden not in dex, "Development-only implementation leaked: " + repr(forbidden)
    assert not any("update_paths.xml" in name for name in archive.namelist())
print("Platform APK exclusion gate passed: no custom APK installer, report job, GitHub report code or token management.")
