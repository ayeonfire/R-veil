import subprocess,time,re,json,os,glob
os.makedirs('out',exist_ok=True)
def sh(c): return subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout
def adb(*a): return subprocess.run(['adb',*a],capture_output=True,text=True)
PK='fr.reveil.app'
adb('root'); time.sleep(4); adb('wait-for-device')
sh('settings put global window_animation_scale 0; settings put global transition_animation_scale 0; settings put global animator_duration_scale 0')
sh('setprop persist.sys.locale fr-FR; settings put system system_locales fr-FR; settings put system screen_off_timeout 1800000')
print(adb('install','-g',glob.glob('app/build/outputs/apk/debug/*.apk')[0]).stdout)
sh(f'dumpsys deviceidle whitelist +{PK}; appops set {PK} USE_FULL_SCREEN_INTENT allow')
# agendas d'exemple : trois, sur deux comptes
now=int(time.time())
def cal(name,acc,color):
    sh(f"content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name={acc}&account_type=LOCAL' --bind account_name:s:{acc} --bind account_type:s:LOCAL --bind name:s:{name} --bind calendar_displayName:s:{name} --bind calendar_color:i:{color} --bind calendar_access_level:i:700 --bind ownerAccount:s:{acc} --bind visible:i:1 --bind sync_events:i:1")
    return re.findall(r'_id=(\d+)',sh("content query --uri content://com.android.calendar/calendars --projection _id"))[-1]
def ev(c,t,b,d): sh(f"content insert --uri content://com.android.calendar/events --bind calendar_id:i:{c} --bind title:s:'{t}' --bind dtstart:l:{b*1000} --bind dtend:l:{(b+d)*1000} --bind eventTimezone:s:Europe/Paris")
c1=cal('Famille','boris',-765666); c2=cal('Travail','boris',-12627531); c3=cal('Sport','club',-16023485)
ev(c1,'Repas',now+1500,3600); ev(c2,'Appel',now+5400,1800); ev(c3,'Match',now+9000,3600)
wk=lambda m:[{"day":d,"minuteOfDay":m} for d in range(1,6)]
data={"version":1,"alarms":[
 {"id":1,"label":"Travail","mode":"EVEN_ODD","evenWeek":wk(345),"oddWeek":wk(390),"minuteOfDay":390,"skipHolidays":True,"sound":"PLAYLIST"},
 {"id":2,"label":"Train","mode":"DATES","dates":["2027-01-14"],"minuteOfDay":310},
 {"id":3,"label":"Week-end","enabled":False,"mode":"WEEKLY","weekDays":[6,7],"minuteOfDay":510}],
 "marks":[{"date":"2027-01-18","kind":"SKIP"},{"date":"2027-01-19","kind":"SKIP"},{"date":"2027-01-21","kind":"FORCE"}],
 "profiles":[{"id":1,"name":"Vacances","alarmIds":[3]}],"settings":{"updateCheck":False}}
def seed(**s):
    d=json.loads(json.dumps(data)); d['settings'].update(s); open('r.json','w').write(json.dumps(d))
    sh(f'am force-stop {PK}'); D=f'/data/user_de/0/{PK}/files'
    adb('push','r.json','/data/local/tmp/r.json')
    u=sh(f'stat -c %u /data/user_de/0/{PK}').strip()
    sh(f'mkdir -p {D}; cp /data/local/tmp/r.json {D}/reveil.json; chown -R {u}:{u} {D}; restorecon -R {D}')
    sh(f'am start -W -n {PK}/.ui.MainActivity'); time.sleep(4)
n=[0]
def shot(name):
    n[0]+=1; f=f'out/{n[0]:02d}-{name}.png'
    open(f,'wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def dump():
    sh('uiautomator dump /sdcard/u.xml'); return sh('cat /sdcard/u.xml')
def tap(t,exact=True,last=False):
    for k in range(3):
        x=dump(); m=[]
        for e in re.findall(r'<node [^>]*>',x):
            tx=re.search(r' text="([^"]*)"',e)[1]; cd=re.search(r'content-desc="([^"]*)"',e)[1]
            if (t in (tx,cd)) if exact else (t in tx or t in cd): m.append([int(v) for v in re.findall(r'\d+',re.search(r'bounds="([^"]*)"',e)[1])])
        if m:
            b=m[-1 if last else 0]; sh(f'input tap {(b[0]+b[2])//2} {(b[1]+b[3])//2}'); time.sleep(1.5); return True
        time.sleep(1)
    print('INTROUVABLE',t); return False
def back(): sh('input keyevent 4'); time.sleep(1.2)
def swipe(): sh('input swipe 540 1900 540 500 300'); time.sleep(1)
adb('logcat','-c')
def sw(t):
    e=[e for e in re.findall(r'<node [^>]*>',dump()) if f'content-desc="{t}"' in e][0]
    b=[int(v) for v in re.findall(r'\d+',re.search(r'bounds="([^"]*)"',e)[1])]; return (b[0]+b[2])//2,(b[1]+b[3])//2,'checked="true"' in e
seed(); shot('accueil')
x,y,av=sw('Réveil Week-end'); sh(f'input tap {x} {y}'); time.sleep(2); _,_,ap=sw('Réveil Week-end'); print('interrupteur',av,'->',ap); shot('allume')
tap('Paramètres'); tap('Ma journée'); time.sleep(1); shot('reglage')
sh('settings put global animator_duration_scale 10'); seed()
x,y,_=sw('Réveil Week-end'); sh(f'input tap {x} {y}')
for k in range(7): shot(f'mouvement{k}')
sh('settings put global animator_duration_scale 0'); seed(ambiance='AUBE'); shot('aube'); seed(theme='DARK'); shot('sombre'); tap('Minuteur'); shot('minuteur')
open('out/crash.txt','w').write(adb('logcat','-d','-s','AndroidRuntime:E').stdout)
