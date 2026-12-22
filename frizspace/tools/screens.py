import pathlib
import re
import subprocess
import time
import xml.etree.ElementTree as xml

directory = pathlib.Path("screenshots")


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=30)


def capture(name):
    image = adb("exec-out", "screencap", "-p")
    if not image.startswith(b"\x89PNG"):
        raise ValueError("Görüntü alınamadı")
    (directory / f"{name}.png").write_bytes(image)


def tap_node(node):
    left, top, right, bottom = map(int, re.findall(r"-?\d+", node.get("bounds")))
    adb("shell", "input", "tap", str((left + right) // 2), str((top + bottom) // 2))
    time.sleep(1)


def wait_for_launcher(nodes):
    labels = {node.get("text"): node for node in nodes.iter("node")}
    if "Pixel Launcher isn't responding" not in labels or "Wait" not in labels:
        return False

    print("Pixel Launcher did not respond. Waiting for the emulator home screen.")
    capture("launcher-timeout")
    tap_node(labels["Wait"])
    return True


def wait_for(label, tap=True):
    for attempt in range(8):
        adb("shell", "uiautomator", "dump", "/sdcard/friz.xml")
        try:
            nodes = xml.fromstring(adb("exec-out", "cat", "/sdcard/friz.xml"))
        except (xml.ParseError, subprocess.CalledProcessError):
            time.sleep(1)
            continue

        if wait_for_launcher(nodes):
            continue

        for node in nodes.iter("node"):
            if label not in (node.get("text"), node.get("content-desc")):
                continue
            if tap:
                tap_node(node)
            return
        time.sleep(1)
    capture("failure")
    raise AssertionError(label)


wait_for("Uygulama ekle", False)
capture("02-FrizSpace-home")
wait_for("Uygulama ekle")
wait_for("Telefondaki uygulamalar", False)
capture("03-FrizSpace-add")
wait_for("Telefondaki uygulamalar")
wait_for("Uygulamaları ara", False)
capture("04-FrizSpace-installed")
wait_for("Uygulamaları ara")
adb("shell", "input", "text", "com.android.settings")
wait_for("Ekle: com.android.settings")
wait_for("2 paket", False)
capture("05-FrizSpace-queued")
wait_for("Cihaz kontrolü")
wait_for("GPU", False)
capture("06-FrizSpace-device")
adb("shell", "input", "keyevent", "KEYCODE_BACK")
wait_for("FrizGuardian")
wait_for("Dosya tarayıcısı", False)
wait_for("91", False)
capture("16-FrizGuardian-practice")
wait_for("Dosya tarayıcısı")
wait_for("com.android.settings", False)
capture("07-catalog")
wait_for("com.android.settings")
wait_for("BYTE hakkında bilgi", False)
capture("08-scan")
wait_for("BYTE hakkında bilgi")
capture("09-help")
