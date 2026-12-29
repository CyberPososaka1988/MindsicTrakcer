"""Walk actual TalkBack nodes rather than relying on a particular screen resolution."""
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

out = Path("build/ui-review")


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=40)


def snapshot(name, expected):
    time.sleep(1)
    for _ in range(4):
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
    if options:
        _, _, x, y = min(options)
        adb("shell", "input", "tap", str(x), str(y))
        return
    raise RuntimeError("No control " + label)


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.8)


try:
    home = snapshot("01-home", "Выбрать CSV")
    tap(home, "Настройки")
    settings = snapshot("02-settings", "Яндекс Музыка")
    tap(settings, "Импорт CSV")
    snapshot("03-import", "Выбрать CSV")
    back()
    back()
    tap(home, "Уведомления")
    snapshot("04-inbox", "Настроить уведомления")
    back()
    tap(home, "Музыка")
    music = snapshot("05-music", "История")
    tap(music, "Обзор")
    overview = snapshot("06-overview", "Вся история")
    tap(overview, "Журнал")
    journal = snapshot("07-journal", "Добавить метку")
    tap(journal, "Добавить метку")
    snapshot("08-marker", "Название события")
    back()
    tap(journal, "Календарь")
    calendar = snapshot("09-calendar", "Сегодня")
    tap(calendar, "Сегодня")
    snapshot("10-day", "Добавить метку")
    back()
    tap(calendar, "Анализ")
    analysis = snapshot("11-analysis", "Эксперименты")
    tap(analysis, "Правила")
    snapshot("12-rules", "Создать правило")
    back()
    tap(analysis, "Эксперименты")
    snapshot("13-experiments", "Создать эксперимент")
    back()
    tap(analysis, "Отчёты")
    snapshot("14-reports", "Период отчёта")
    back()
    tap(analysis, "Главная")
    adb("shell", "cmd", "uimode", "night", "yes")
    snapshot("15-night", "Выбрать CSV")
finally:
    (out / "runtime.log").write_bytes(adb("logcat", "-d", "-s", "AndroidRuntime:E"))
    adb("shell", "cmd", "uimode", "night", "no")

