"""Check the real app without uploading photos or writing scores.

Requires a configured Firebase project and running emulator. The test changes
the difficulty temporarily and restores it. Visually inspect ui-submit.png for
map tiles; a map callback alone does not prove Google authorized tile loading.
"""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import time
import xml.etree.ElementTree as ET

ADB = os.environ.get('ADB', shutil.which('adb') or str(Path.home() / 'Library/Android/sdk/platform-tools/adb'))
SERIAL = os.environ.get('ANDROID_SERIAL', 'emulator-5554')
PKG = 'edu.umd.geoguessr'
WORK = Path(os.environ.get('UMD_TEST_OUTPUT', str(Path(__file__).resolve().parents[1] / 'build/ui-smoke')))
checks = []


def adb(*args):
    return subprocess.check_output([ADB, '-s', SERIAL, *args], stderr=subprocess.PIPE, timeout=30)


def tree():
    adb('shell', 'uiautomator', 'dump', '/sdcard/umd-window.xml')
    return ET.fromstring(adb('shell', 'cat', '/sdcard/umd-window.xml'))


def find(control, nodes=None):
    for attempt in range(4 if nodes is None else 1):
        for n in (nodes if nodes is not None else tree()).iter('node'):
            if n.get('resource-id') == f'{PKG}:id/{control}':
                return n
        if nodes is None and attempt < 3:
            time.sleep(0.5)
    raise AssertionError(f'Missing control: {control}')


def tap_node(n, fraction=0.5):
    x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
    adb('shell', 'input', 'tap', str(int(x1 + (x2 - x1) * fraction)), str((y1 + y2) // 2))


def tap(control):
    for attempt in range(4):
        try:
            tap_node(find(control))
            return
        except AssertionError:
            if attempt == 3:
                raise
            adb('shell', 'input', 'swipe', '20', '1900', '20', '700', '300')


def check(name, condition):
    assert condition, name
    checks.append(name)
    print('PASS:', name, flush=True)


def start():
    adb('shell', 'am', 'start', '-f', '0x14000000', '-n', f'{PKG}/.controller.ChallengesActivity')
    find('mode')


def run():
    WORK.mkdir(parents=True, exist_ok=True)
    adb('shell', 'am', 'force-stop', PKG)
    start()
    previous_difficulty = None
    try:
        nodes = tree()
        check('Firebase app is selected', find('mode', nodes).get('text') == 'Student photos from Firebase')
        for _ in range(10):
            status = find('status').get('text', '')
            if 'Loading' not in status:
                break
            time.sleep(1)
        check('Challenge browser has no service error', status.startswith('No challenges at this difficulty.') or status.startswith('Choose a challenge'))
        previous_difficulty = find('difficultyLabel').get('text', '').split(': ')[-1]
        tap_node(find('difficulty'), 0.95)
        check('Difficulty listener selects Hard', 'Hard' in find('difficultyLabel').get('text', ''))
        tap('submitPhoto')
        nodes = tree()
        check('Photo picker action is available', find('choosePhoto', nodes).get('enabled') == 'true')
        check('College Park campus is named', any('University of Maryland, College Park' in n.get('text', '') for n in nodes.iter('node')))
        check('Maps key is configured', not any('Google Maps needs your API key' in n.get('text', '') for n in nodes.iter('node')))
        for _ in range(4):
            tap('mapBox')
            if 'Photo location selected' in find('selection').get('text', ''):
                break
        check('Map tap selects the photo location', 'Photo location selected' in find('selection').get('text', ''))
        # The blank title fails before reaching the upload repository.
        tap('publish')
        check('Incomplete submission is validated locally', '3–80' in find('status').get('text', ''))
        (WORK / 'ui-submit.png').write_bytes(adb('exec-out', 'screencap', '-p'))
        tap('choosePhoto')
        check('Android file picker opens', any('documentsui' in n.get('package', '') for n in tree().iter('node')))
        adb('shell', 'input', 'keyevent', '4')
        (WORK / 'ui-results.json').write_text(json.dumps({'checks': checks, 'manual_check': 'Inspect ui-submit.png for map tiles.', 'not_tested': ['Photo upload', 'Cloud score write', 'Complete round', 'Google test ad']}, indent=2))
    finally:
        start()
        if previous_difficulty in ('Easy', 'Medium', 'Hard'):
            tap_node(find('difficulty'), {'Easy': 0.05, 'Medium': 0.5, 'Hard': 0.95}[previous_difficulty])


if __name__ == '__main__':
    run()
