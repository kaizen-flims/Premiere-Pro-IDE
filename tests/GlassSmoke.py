"""Exercise the local debug build on a fresh Android CI emulator using synthetic offline data."""
import json
import re
import subprocess
import time
from pathlib import Path
import xml.etree.ElementTree as ET

APP = "com.podium.air"
out = Path("ui-checks")
out.mkdir(exist_ok=True)


def adb(*args, data=None):
    return subprocess.check_output(["adb", "-e", *map(str,args)], input=data, timeout=60)


def shell(*args):
    return adb("shell",*args).decode().strip()


def fixture(path, data):
    adb("shell","run-as",APP,"sh","-c",f"'cat > {path}'",data=data.encode())


def screen(name):
    time.sleep(1)
    (out / f"{name}.png").write_bytes(adb("exec-out","screencap","-p"))
    assert shell("pidof",APP) == pid, "App process stopped"
    print("Captured", name, flush=True)


def find(target, tap=False):
    for _ in range(5):
        try:
            shell("uiautomator dump /sdcard/view.xml >/dev/null")
            tree = ET.fromstring(shell("cat /sdcard/view.xml"))
        except (ET.ParseError, subprocess.CalledProcessError):
            time.sleep(2)
            continue
        for node in tree.iter("node"):
            if any(target in node.get(key,"") for key in ("text","content-desc")):
                if tap:
                    x,y,w,h=map(int,re.findall(r"\d+",node.get("bounds")))
                    shell("input","tap",(x+w)//2,(y+h)//2)
                print("Found",target,flush=True)
                return
        time.sleep(2)
    screen("missing-"+target.replace(" ","-"))
    raise AssertionError("Missing "+target)


def swipe():
    shell("input swipe 340 1270 340 290 460")
    time.sleep(2)


shell("wm size 720x1600")
shell("wm density 320")
shell("input keyevent KEYCODE_WAKEUP")
shell("wm dismiss-keyguard")
shell("cmd connectivity airplane-mode enable")
shell("run-as",APP,"mkdir -p shared_prefs files/listening")
fixture("shared_prefs/bitchord_settings.xml",
        '<map><boolean name="onboarding_complete" value="true"/><boolean name="liquid_glass" value="true"/></map>')
fixture("files/listening/2026-10.json",json.dumps({
    "month":"2026-10","days":{"1":3600000},"hours":[3600000]+[0]*23,
    "tracks":[{"title":"After the Rain","id":"fixture-one","artist":"North","ms":3600000,"plays":10}],
    "artists":[{"name":"North","ms":3600000,"plays":10}]}))
shell("am start -W -n "+APP+"/com.music.bitchord.MainActivity")
time.sleep(10)
pid=shell("pidof",APP)
assert pid
screen("01-home")
find("Open Encore",True)
time.sleep(4)
screen("02-dashboard")
find("Highlight Reel",True)
time.sleep(2)
screen("03-welcome")
find("Swipe up")
swipe()
time.sleep(10)
screen("04-year")
find("Your year")
time.sleep(4)
find("Your year")
swipe()
time.sleep(7)
screen("05-artist")
find("Top Artist")
find("Share",True)
time.sleep(2)
screen("06-share")
find("Share Image")
shell("input keyevent KEYCODE_BACK")
time.sleep(1)
shell("input keyevent KEYCODE_BACK")
time.sleep(1)
shell("input keyevent KEYCODE_BACK")
time.sleep(2)
screen("07-return")
find("Open Encore")
find("Library",True)
time.sleep(2)
screen("08-library")
find("Switch account",True)
time.sleep(2)
screen("09-settings")
find("Settings")
print("Passed Home, dashboard, highlight paging, hold, share picker, return, library and settings",flush=True)
