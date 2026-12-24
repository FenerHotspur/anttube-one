#!/usr/bin/env python3
"""On-device smoke test for ANTTUBE ONE (Android TV emulator or any debuggable test device).
usage: smoke.py <debug apk> <probe apk> <out dir>
Every check can fail. Never run it on the owner's TV: it installs and removes a small probe app."""
import re, subprocess, sys, time, os, random
APK, PROBE, OUT = sys.argv[1:4]; os.makedirs(OUT, exist_ok=True)
PK, MAIN = "dk.anttube.one", "dk.anttube.one/.MainActivity"
res = []
def adb(*a, t=60):
    return subprocess.run(["adb", *a], capture_output=True, text=True, timeout=t).stdout
def sh(c, t=60): return adb("shell", c, t=t)
def key(*k, d=.25):
    for x in k: sh(f"input keyevent {x}"); time.sleep(d)
def focus():
    m = re.search(r"mCurrentFocus=.*? (\S+)}", sh("dumpsys window")); return m.group(1) if m else "none"
def pid(): return sh(f"pidof {PK}").strip()
def ui():
    for _ in range(4):
        sh("rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml"); x = sh("cat /sdcard/u.xml")
        if "<hierarchy" in x: return x
        time.sleep(1)
    return ""
def shot(n):
    with open(f"{OUT}/{n}.png", "wb") as f: f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
def start(extra=""): sh(f"am start -n {MAIN} {extra}"); time.sleep(2.5)
def check(n, ok, info=""): res.append(ok); print(("PASS" if ok else "FAIL"), n, info, flush=True)
def theme(): m = re.search(r'name="theme">(\w+)<', sh(f"run-as {PK} cat shared_prefs/anttube_one.xml")); return m.group(1) if m else "original"
def hold(code, s):                      # a real physical hold: the key goes up after the new window is in front
    adb("emu", "event", "send", f"EV_KEY:{code}:1"); time.sleep(s); adb("emu", "event", "send", f"EV_KEY:{code}:0")
def total():
    m = re.search(r"ALL APPLICATIONS · (\d+)", ui()); return int(m.group(1)) if m else -1

adb("uninstall", "test.probe.app"); adb("uninstall", PK)
check("install", "Success" in adb("install", "-r", APK, t=180)); adb("logcat", "-c")
cold = []
for _ in range(5):
    sh(f"am force-stop {PK}"); time.sleep(1)
    m = re.search(r"TotalTime: (\d+)", sh(f"am start -W -n {MAIN}")); cold.append(int(m.group(1)) if m else -1); time.sleep(1.5)
check("cold start", min(cold) > 0, f"ms={cold} median={sorted(cold)[2]}")

random.seed(7)
for th in ["original", "blade", "play", "cinema", "signal", "glass"]:
    start(f"--es theme {th}"); p0 = pid(); shot("theme_" + th)
    lost = 0
    for i in range(40):
        key(random.choice([19, 20, 20, 21, 22, 22]), d=.06)
        if i % 10 == 9 and 'focused="true"' not in ui(): lost += 1
    check(f"theme {th}: 40 random D-pad keys", pid() == p0 and focus().startswith(PK) and lost == 0, f"focus lost {lost}x, window {focus()}")
    shot("nav_" + th)

# an app installed while another app is in front (what the Play Store does)
start("--es theme original"); a = total()
sh("am start -a android.settings.SETTINGS"); time.sleep(3)
adb("install", "-r", PROBE); time.sleep(2); start(); time.sleep(1.5); b = total()
check("app installed in background appears", b == a + 1, f"{a} -> {b}")
sh("am start -a android.settings.SETTINGS"); time.sleep(3); adb("uninstall", "test.probe.app"); time.sleep(2); start(); time.sleep(1.5); c = total()
check("app removed in background disappears", c == a, f"{a} -> {c}")

# package change while the theme picker is open must not steal the focus
start("--es theme original"); key(82); time.sleep(1); key(22); adb("install", "-r", PROBE); time.sleep(3); key(23); time.sleep(1.5)
check("theme picker keeps focus during an install", theme() == "blade" and focus().startswith(PK), f"theme={theme()} window={focus()}")
adb("uninstall", "test.probe.app"); time.sleep(2)

# holding MENU for real
start("--es theme original"); hold("KEY_MENU", 1.6); time.sleep(1.5)
check("hold MENU: switcher stays open after release", "AppSwitcher" in focus(), focus()); shot("switcher")
key(4); time.sleep(1)
sh(f"am start -n {PK}/.AppSwitcherActivity"); time.sleep(2); key(82); time.sleep(1)
check("MENU closes the switcher", "AppSwitcher" not in focus(), focus())

start(); sh(f"am start -n {MAIN} --es open cc --es section sources"); time.sleep(2)
check("control center opens", "ControlCenter" in focus(), focus()); shot("control_center")
key(20, 20, 20, 20, 22, 20, 20, 4, 4); time.sleep(1); check("BACK leaves the control center", "MainActivity" in focus(), focus())

# threads must not pile up when the launcher is closed and opened again
def threads(): return len([x for x in sh(f"run-as {PK} sh -c 'cat /proc/{pid()}/task/*/comm'").split("\n") if x.startswith(("pool-", "anttube-icons"))])
start(); t0 = threads()
for _ in range(6): key(4, 4, d=.4); time.sleep(1); start()
t1 = threads(); check("no thread leak after 6 reopenings", t1 <= t0 + 1, f"{t0} -> {t1}")

m = re.search(r"TOTAL PSS:\s+(\d+)", sh(f"dumpsys meminfo {PK}")); print("INFO memory PSS KB", m.group(1) if m else "?")
log = adb("logcat", "-d", "-v", "brief"); open(f"{OUT}/logcat.txt", "w").write(log)
check("no crash, no ANR", "FATAL EXCEPTION" not in log and f"ANR in {PK}" not in log)
print(f"RESULT {sum(res)} PASS / {len(res) - sum(res)} FAIL"); sys.exit(0 if all(res) else 1)
