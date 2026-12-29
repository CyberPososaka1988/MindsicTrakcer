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
    for attempt in range(6):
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
            time.sleep(0.5)
            return
        if attempt < 5:
            adb("shell", "input", "swipe", "540", "1550", "540", "650", "300")
            time.sleep(0.5)
            adb("shell", "uiautomator", "dump", "/sdcard/review.xml")
            root = ET.fromstring(adb("exec-out", "cat", "/sdcard/review.xml"))
    raise RuntimeError("No visible control after scrolling: " + label)


def back():
    adb("shell", "input", "keyevent", "4")
    time.sleep(0.8)


try:
    home = snapshot("01-home", "Главная")
    tap(home, "Музыка")
    music = snapshot("02-music", "Музыка")
    tap(music, "Музыкальные эпохи")
    snapshot("03-music-eras", "Музыкальные эпохи")
    back()
    music = snapshot("04-music-back", "Музыка")
    tap(music, "Связи музыки и оценок")
    snapshot("05-music-links", "Связи с музыкой")
    back()
    music = snapshot("06-music-links-back", "Музыка")
    tap(music, "Журнал")
    journal = snapshot("07-journal", "Журнал")
    tap(journal, "Добавить метку")
    snapshot("08-marker-editor", "Метка")
    back()
    journal = snapshot("09-journal-back", "Журнал")
    tap(journal, "Календарь")
    calendar = snapshot("10-calendar", "Сегодня")
    tap(calendar, "Сегодня")
    snapshot("11-day-detail", "День")
    back()
    journal = snapshot("12-journal-calendar-back", "Журнал")
    tap(journal, "Анализ")
    analysis = snapshot("13-analysis", "Анализ")
    tap(analysis, "Сравнить с собственной историей")
    snapshot("14-personal-baseline", "Личный уровень")
    back()
    analysis = snapshot("15-analysis-baseline-back", "Анализ")
    tap(analysis, "Исследовательские сопоставления")
    snapshot("16-analysis-links", "Связи с музыкой")
    back()
    analysis = snapshot("17-analysis-links-back", "Анализ")
    tap(analysis, "Отчёты")
    snapshot("18-reports", "Отчёты")
    back()
    analysis = snapshot("19-analysis-back", "Анализ")
    tap(analysis, "Главная")
    home = snapshot("20-home-return", "Главная")
    tap(home, "Настройки")
    settings = snapshot("21-settings", "Настройки")
    tap(settings, "Состав и порядок блоков")
    snapshot("22-dashboard-editor", "Блоки главной")
    back()
    settings = snapshot("23-settings-dashboard-back", "Настройки")
    tap(settings, "Яндекс Музыка")
    account = snapshot("24-yandex-account", "Яндекс Музыка")
    tap(account, "Интервал")
    snapshot("25-sync-interval", "Синхронизация")
    back()
    account = snapshot("26-yandex-account-back", "Яндекс Музыка")
    back()
    settings = snapshot("27-settings-back", "Настройки")
    tap(settings, "Mind Tracker")
    snapshot("28-csv-import", "Импорт CSV")
    back()
    settings = snapshot("29-settings-import-back", "Настройки")
    tap(settings, "Создание и восстановление ZIP")
    snapshot("30-backup", "Резервные копии")
    back()
    settings = snapshot("31-settings-backup-back", "Настройки")
    tap(settings, "Проверки и уведомления")
    automation = snapshot("32-automation", "Расписание")
    tap(automation, "Правила")
    snapshot("33-rules", "Правила")
    back()
    automation = snapshot("34-automation-back", "Расписание")
    tap(automation, "Эксперименты")
    snapshot("35-experiments", "Эксперименты")
    back()
    automation = snapshot("36-automation-after-experiments", "Расписание")
    back()
    settings = snapshot("37-settings-return", "Настройки")
    tap(settings, "Версия и диагностика")
    about = snapshot("38-about", "О приложении")
    tap(about, "Проверить и отправить технический отчёт")
    snapshot("39-diagnostic", "Сообщить об ошибке")
    back()
    about = snapshot("40-about-back", "О приложении")
    back()
    settings = snapshot("41-settings-about-back", "Настройки")
    back()
    home = snapshot("42-home-final", "Главная")
    tap(home, "Уведомления")
    snapshot("43-inbox", "Уведомления")
    back()
    adb("shell", "cmd", "uimode", "night", "yes")
    snapshot("44-night-home", "Главная")
finally:
    (out / "runtime.log").write_bytes(adb("logcat", "-d", "-s", "AndroidRuntime:E"))
    adb("shell", "cmd", "uimode", "night", "no")
