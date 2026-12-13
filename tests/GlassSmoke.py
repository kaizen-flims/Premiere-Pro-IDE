"""Exercise the local debug build on a fresh Android CI emulator using synthetic offline data."""
import os
import json
import re
import subprocess
import time
from pathlib import Path
import xml.etree.ElementTree as ET
from PIL import Image, ImageChops, ImageStat

APP = "com.podium.air"
out = Path("ui-checks")
out.mkdir(exist_ok=True)


def adb(*args, data=None):
    return subprocess.check_output(["adb", "-e", *map(str,args)], input=data, timeout=20)


def shell(*args):
    return adb("shell",*args).decode().strip()


def fixture(path, data):
    adb("shell","run-as",APP,"sh","-c",f"'cat > {path}'",data=data.encode())


def screen(name):
    time.sleep(1)
    shell("screencap -p /sdcard/check.png")
    adb("pull","/sdcard/check.png",out/f"{name}.png")
    assert shell("pidof",APP) == pid, "App process stopped"
    print("Captured", name, flush=True)


def changed(before,after,hold=False):
    def body(name):
        with Image.open(out / (name + ".png")) as im:
            return im.convert("RGB").crop((26,240,694,1320))
    diff = ImageStat.Stat(ImageChops.difference(body(before),body(after)))
    error = sum(diff.mean)/3
    print(before,after,"Mean pixel difference",round(error,2),flush=True)
    assert (error < 4 if hold else error > 6), (before,after,error)


def find(target, tap=False, fallback=None):
    for _ in range(2 if fallback else 5):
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
        print("Visible labels",[(n.get('text') or n.get('content-desc'))[:52] for n in tree.iter('node')
              if n.get('text') or n.get('content-desc')][:18],flush=True)
        time.sleep(2)
    if fallback:
        print("Using screen bounds for",target,flush=True)
        shell("input","tap",*fallback)
        return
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
mode=os.getenv("SCENARIO","reel")
if mode=="navigation":
    find("Library",True,(480,1480))
    time.sleep(2)
    screen("08-library")
    changed("01-home","08-library")
    find("Home",True,(100,1480))
    time.sleep(2)
    screen("09-return")
    find("Open Encore")
    print("Passed native dock navigation in both directions",flush=True)
    raise SystemExit
if mode=="settings":
    find("Switch account",True,(646,137))
    time.sleep(2)
    screen("10-settings")
    for i in range(4):
        shell("uiautomator dump /sdcard/view.xml >/dev/null")
        tree=ET.fromstring(shell("cat /sdcard/view.xml"))
        # Compose also exposes rows that are just behind the floating dock.
        if any(n.get("text")=="Liquid Glass" and
               180<int(re.findall(r"\d+",n.get("bounds"))[1])<1260
               for n in tree.iter('node')): break
        shell("input swipe 330 1160 330 610 650")
        time.sleep(1)
    find("Liquid Glass", True)
    time.sleep(2)
    screen("11-glass")
    find("Classic")
    find("Controls",True)
    time.sleep(1)
    screen("14-controls")
    find("Material")
    find("Motion",True)
    time.sleep(1)
    screen("12-motion")
    find("Slide duration")
    find("Lens",True)
    time.sleep(1)
    screen("13-lens")
    find("Selection lens")
    print("Passed dedicated native glass editor, motion and lens",flush=True)
    raise SystemExit
find("Open Encore",True)
time.sleep(8)
screen("02-dashboard")
find("Highlight Reel",True,(360,765))
time.sleep(2)
screen("03-welcome")
changed("02-dashboard","03-welcome")
swipe()
time.sleep(12)
screen("04-year")
changed("03-welcome","04-year")
time.sleep(4)
screen("04-still")
changed("04-year","04-still",hold=True)
swipe()
time.sleep(12)
screen("05-artist")
changed("04-year","05-artist")
find("Share",True)
time.sleep(2)
screen("06-share")
changed("05-artist","06-share")
shell("input keyevent KEYCODE_BACK")
time.sleep(1)
shell("input keyevent KEYCODE_BACK")
time.sleep(1)
shell("input keyevent KEYCODE_BACK")
time.sleep(2)
screen("07-return")
find("Open Encore")
print("Passed native hero, Home, dashboard, manual paging, hold, share picker and return",flush=True)
