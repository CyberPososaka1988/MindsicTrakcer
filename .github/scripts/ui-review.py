"""Exercise the integrated app UI through TalkBack-visible controls on the CI emulator."""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

out = Path("build/ui-review")
out.mkdir(parents=True, exist_ok=True)


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40)


def snapshot(name, expected):
    time.sleep(1)
    raw = b""
    for _ in range(6):
        adb("shell", "uiautomator", "dump", "/sdcard/review.xml")
        raw = adb("exec-out", "cat", "/sdcard/review.xml")
        (out / (name + ".xml")).write_bytes(raw)
        root = ET.fromstring(raw)
        if any(expected in (n.get("text", "") + n.get("content-desc", "")) for n in root.iter("node")):
            break
        time.sleep(1)
    (out / (name + ".png")).write_bytes(adb("exec-out", "screencap", "-p"))
    if expected not in raw.decode():
        raise RuntimeError("Missing " + expected + " on " + name)
    print("Verified", name, flush=True)
    return root


def tap(root, label):
    options = []
    for node in root.iter("node"):
        names = (node.get("text", ""), node.get("content-desc", ""))
        if any(label in name for name in names):
            a, b, c, d = map(int, re.findall(r"-?\d+", node.attrib["bounds"]))
            if c > a and d > b:
                options.append((label not in names, (c-a)*(d-b), (c+a)//2, (b+d)//2))
    if not options:
        raise RuntimeError("No visible control: " + label)
    _, _, x, y = min(options)
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.5)


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.8)


try:
    home = snapshot("01-home", "Главная")
    tap(home, "Музыка")
    music = snapshot("02-music", "Музыка")
    tap(music, "Журнал")
    journal = snapshot("03-journal", "Журнал")
    tap(journal, "Анализ")
    analysis = snapshot("04-analysis", "Анализ")
    tap(analysis, "Отчёты")
    snapshot("05-reports", "Отчёты")
    back()
    analysis = snapshot("06-analysis-back", "Анализ")
    tap(analysis, "Главная")
    home = snapshot("07-home-return", "Главная")
    tap(home, "Настройки")
    settings = snapshot("08-settings", "Настройки")
    tap(settings, "Яндекс Музыка")
    snapshot("09-yandex-account", "Яндекс Музыка")
    back()
    settings = snapshot("10-settings-back", "Настройки")
    tap(settings, "Mind Tracker")
    snapshot("11-csv-import", "Импорт CSV")
    back()
    settings = snapshot("12-settings-import-back", "Настройки")
    tap(settings, "Создание и восстановление ZIP")
    snapshot("13-backup", "Резервные копии")
    back()
    settings = snapshot("14-settings-backup-back", "Настройки")
    tap(settings, "Проверки и уведомления")
    automation = snapshot("15-automation", "Расписание")
    tap(automation, "Правила")
    snapshot("16-rules", "Правила")
    back()
    automation = snapshot("17-automation-back", "Расписание")
    tap(automation, "Эксперименты")
    snapshot("18-experiments", "Эксперименты")
    back()
    settings = snapshot("19-settings-return", "Настройки")
    back()
    home = snapshot("20-home-final", "Главная")
    tap(home, "Уведомления")
    snapshot("21-inbox", "Уведомления")
    back()
    adb("shell", "cmd", "uimode", "night", "yes")
    snapshot("22-night-home", "Главная")
finally:
    (out / "runtime.log").write_bytes(adb("logcat", "-d", "-s", "AndroidRuntime:E"))
    adb("shell", "cmd", "uimode", "night", "no")
