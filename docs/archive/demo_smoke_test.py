import subprocess, time, json, re, os, shutil, xml.etree.ElementTree as ET
from pathlib import Path
ADB=os.environ.get('ADB',shutil.which('adb') or str(Path.home()/'Library/Android/sdk/platform-tools/adb'))
SERIAL=os.environ.get('ANDROID_SERIAL','emulator-5554')
WORK=Path(os.environ.get('UMD_TEST_OUTPUT',str(Path(__file__).resolve().parents[1]/'build/ui-smoke')))
WORK.mkdir(parents=True,exist_ok=True)
PKG='edu.umd.geoguessr.demo'
checks=[]
def adb(*args):
    p=subprocess.run([ADB,'-s',SERIAL,*args],capture_output=True,timeout=30)
    if p.returncode: raise RuntimeError(p.stderr.decode())
    return p.stdout
def tree():
    adb('shell','uiautomator','dump','/sdcard/umd-window.xml')
    return ET.fromstring(adb('shell','cat','/sdcard/umd-window.xml'))
def find(id=None,text=None):
    for n in tree().iter('node'):
        if (id and n.get('resource-id','').endswith(':id/'+id)) or (text and text in n.get('text','')):
            return n
    raise AssertionError(f'Missing control id={id} text={text}')
def tap(id=None,text=None):
    for attempt in range(4):
        try:
            n=find(id,text)
            break
        except AssertionError:
            if attempt == 3: raise
            adb('shell','input','swipe','20','1900','20','700','300')
    a=list(map(int,re.findall(r'\d+',n.get('bounds'))))
    adb('shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2)); time.sleep(.35)
def screenshot(name): (WORK/(name+'.png')).write_bytes(adb('exec-out','screencap','-p'))
def check(name, condition):
    assert condition,name
    checks.append(name); print('PASS:',name,flush=True)
def finish_checks(skipped=None):
    result={'ui_checks':checks,'skipped':skipped or []}
    print(json.dumps(result,indent=2),flush=True)
    (WORK/'ui-results.json').write_text(json.dumps(result,indent=2))
def start():
    adb('shell','am','start','-f','0x14000000','-n',PKG+'/edu.umd.geoguessr.controller.ChallengesActivity')
    time.sleep(.6)
def run():
    start()
    check('Challenge browser displays local demo label', 'LOCAL DEMO' in find(id='mode').get('text',''))
    n=find(id='difficulty'); a=list(map(int,re.findall(r'\d+',n.get('bounds'))))
    adb('shell','input','tap',str(a[2]-50),str((a[1]+a[3])//2))
    check('SeekBar listener filters to hard challenges', 'Hard' in find(id='difficultyLabel').get('text','') and find(text='Photo 1 · hard') is not None)
    before=find(id='sound').get('checked'); tap(id='sound')
    adb('shell','am','force-stop',PKG); start()
    check('Difficulty persists across process restart','Hard' in find(id='difficultyLabel').get('text',''))
    check('Sound preference persists across process restart',find(id='sound').get('checked') != before)
    screenshot('ui-challenges')
    tap(text='Photo 1 · hard')
    check('Guess is disabled before selecting a pin',find(id='submitGuess').get('enabled') == 'false')
    if any('Google Maps needs your API key' in n.get('text','') for n in tree().iter('node')):
        check('College Park campus is explicitly named',find(text='University of Maryland, College Park') is not None)
        check('Missing Maps key shows setup instructions',find(text='Google Maps needs your API key') is not None)
        n=find(id='mapBox'); a=list(map(int,re.findall(r'\d+',n.get('bounds'))))
        adb('shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2))
        check('Setup panel cannot place a fake guess',find(id='submitGuess').get('enabled') == 'false')
        screenshot('ui-map-setup')
        adb('shell','input','keyevent','4'); time.sleep(.4)
        start(); tap(id='submitPhoto')
        check('Photo submission also uses the shared map setup panel',find(text='Google Maps needs your API key') is not None)
        tap(id='publish')
        check('Incomplete photo submission shows validation','3–80' in find(id='status').get('text',''))
        finish_checks(['Google map tiles, tap selection, result markers, and complete rounds require a configured Maps SDK for Android key.'])
        return
    n=find(id='mapBox'); a=list(map(int,re.findall(r'\d+',n.get('bounds')))); adb('shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2))
    check('Selecting a map point enables guessing',find(id='submitGuess').get('enabled') == 'true')
    screenshot('ui-guess')
    adb('shell','am','force-stop',PKG); start()
    tap(id='resumeRound')
    check('Selected pin survives process restart',find(id='submitGuess').get('enabled') == 'true')
    tap(id='submitGuess')
    check('Results share challenge data and show score','points' in find(id='score').get('text','') and '1 of 5' in find(id='total').get('text',''))
    screenshot('ui-results')
    tap(id='next')
    check('Next photo updates completed guesses progress','1 of 5' in find(id='progressLabel').get('text',''))
    adb('shell','settings','put','system','accelerometer_rotation','0')
    adb('shell','settings','put','system','user_rotation','1'); time.sleep(1)
    check('Round progress survives screen rotation','1 of 5' in find(id='progressLabel').get('text',''))
    adb('shell','settings','put','system','user_rotation','0'); time.sleep(.5)
    adb('shell','input','keyevent','4'); time.sleep(.4)
    # A new browser instance can be resumed from the task even if Back restored it.
    start(); tap(id='submitPhoto')
    check('Photo submission screen opens',find(id='choosePhoto') is not None)
    # Publish is at the bottom on small displays.
    adb('shell','input','swipe','20','1900','20','700','300')
    tap(id='publish')
    check('Incomplete photo submission shows validation','3–80' in find(id='status').get('text',''))
    screenshot('ui-submit')
    adb('shell','input','keyevent','4'); time.sleep(.4)
    tap(id='resumeRound')
    tap(id='next')
    for completed in range(2,6):
        n=find(id='mapBox'); a=list(map(int,re.findall(r'\d+',n.get('bounds')))); adb('shell','input','tap',str((a[0]+a[2])//2),str((a[1]+a[3])//2))
        tap(id='submitGuess')
        check(f'Round advances to {completed} completed guesses',f'{completed} of 5' in find(id='total').get('text',''))
        if completed < 5: tap(id='next')
    check('Round ends after five guesses',find(id='next').get('text') == 'Round complete')
    tap(id='next')
    check('Browser reads the personal best score','Personal best guess' in find(id='status').get('text',''))
    finish_checks()
if __name__ == '__main__':
    try:
        run()
    finally:
        adb('shell','settings','put','system','user_rotation','0')
