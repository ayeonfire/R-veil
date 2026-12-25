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
# agenda d'exemple
sh("content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=t&account_type=LOCAL' --bind account_name:s:t --bind account_type:s:LOCAL --bind name:s:Famille --bind calendar_displayName:s:Famille --bind calendar_access_level:i:700 --bind ownerAccount:s:t --bind visible:i:1 --bind sync_events:i:1")
cid=re.search(r'_id=(\d+)',sh("content query --uri content://com.android.calendar/calendars --projection _id"))
now=int(time.time())
def ev(t,b,d): sh(f"content insert --uri content://com.android.calendar/events --bind calendar_id:i:{cid[1]} --bind title:s:'{t}' --bind dtstart:l:{b*1000} --bind dtend:l:{(b+d)*1000} --bind eventTimezone:s:Europe/Paris")
if cid:
    ev('Repas',now+600,3600); ev('Appel',now+5400,1800)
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
seed(); shot('accueil'); swipe(); shot('accueil-bas'); sh('input swipe 540 500 540 1900 300'); time.sleep(1)
tap('Sauter ce réveil'); shot('apres-sauter'); tap('Annuler'); shot('apres-annuler')
tap('Décaler de 15 min'); shot('apres-decaler'); tap('Annuler'); time.sleep(1)
tap('Ma journée'); shot('ma-journee'); swipe(); shot('ma-journee-bas'); back()
tap('5 min'); shot('minuteur'); tap('Calendrier'); shot('calendrier'); tap('Mois suivant'); tap('mardi 12 janvier',False); shot('calendrier-jour')
before=sh(f'cat /data/user_de/0/{PK}/files/reveil.json').count('"date"'); print('marques inchangées après consultation', before)
tap('Congé'); shot('calendrier-conge'); swipe(); shot('calendrier-bas'); tap('Toutes les règles'); shot('sans-reveil'); back()
tap('Chrono'); shot('chrono'); tap('Réveil'); tap('Paramètres'); shot('parametres')
for p in ['Fiabilité','Sons et nouveaux réveils','Apparence','Sommeil et profils','Sauvegarde']:
    if p in('Sauvegarde','Sommeil et profils'): swipe()
    tap(p); shot('p-'+p.split()[0]); swipe(); shot('p-'+p.split()[0]+'-bas')
    if p=='Sommeil et profils' and tap('Appliquer'): shot('profil-confirmation'); tap('Annuler')
    back()
back(); tap('Travail'); shot('modifier'); back()
seed(ambiance='AUBE'); shot('aube-accueil'); tap('Calendrier'); shot('aube-calendrier'); tap('Minuteur'); shot('aube-minuteur'); tap('Paramètres'); shot('aube-parametres')
seed(ambiance='CLASSIQUE'); shot('classique-accueil'); tap('Calendrier'); shot('classique-calendrier')
seed(theme='DARK'); shot('sombre-accueil'); tap('Calendrier'); shot('sombre-calendrier'); tap('Paramètres'); shot('sombre-parametres')
sh('settings put system font_scale 1.3'); seed(); shot('police-130'); tap('Calendrier'); shot('police-130-calendrier'); sh('settings put system font_scale 1.0')
open('out/crash.txt','w').write(adb('logcat','-d','-s','AndroidRuntime:E').stdout)
seed(); sh(f'dumpsys alarm > /sdcard/a.txt'); open('out/alarm.txt','w').write('\n'.join(l for l in sh('cat /sdcard/a.txt').splitlines() if PK in l)[:6000])
# une vraie sonnerie, écran éteint, par le test « 1 minute »
tap('Prêt à sonner',False) or tap('À vérifier',False); swipe(); swipe(); shot('fiabilite-tests'); tap('Tester : sonner dans 1 minute'); shot('test-lance'); sh('input keyevent 223'); time.sleep(68); shot('sonnerie')
open('out/crash2.txt','w').write(adb('logcat','-d','-s','AndroidRuntime:E').stdout)
