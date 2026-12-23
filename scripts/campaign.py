import subprocess, time, os, sys, hashlib, re
ADB=os.path.expanduser('~/Library/Android/sdk/platform-tools/adb')
ROOT=os.path.dirname(os.path.abspath(__file__))
os.chdir(ROOT)
import os as _os
PAYLOAD=_os.environ.get('PAYLOAD','exp-repo/build/yupei/f32')
PBIN=_os.path.basename(PAYLOAD)
SU='exp-repo/build/yupei/su'
LOGDIR='logs'

def adb(*a, timeout=60, inp=None):
    return subprocess.run([ADB]+list(a), capture_output=True, text=True, timeout=timeout, input=inp)

def md5(f): return hashlib.md5(open(f,'rb').read()).hexdigest()

def wait_boot(timeout=300):
    t0=time.time()
    while time.time()-t0<timeout:
        r=adb('shell','getprop','sys.boot_completed')
        if r.stdout.strip()=='1': return True
        time.sleep(4)
    return False

def thermal():
    r=adb('shell','cat /sys/class/thermal/thermal_zone15/temp')
    try: return int(r.stdout.strip())
    except: return 0

def root_check():
    r=adb('shell',"printf 'id\\nexit\\n' | /data/local/tmp/su --client")
    return r.stdout

def run_boot(n):
    log=f'{LOGDIR}/camp-{time.strftime("%H%M%S")}-b{n}.log'
    if not wait_boot(): print('no device'); return 'no_device', log
    adb('reboot'); time.sleep(6)
    if not wait_boot(): print('boot timeout'); return 'no_boot', log
    time.sleep(35)
    # 加 kprobe 放大 posix_cpu_timer_del 的执行开销（shell 可写 kprobe_events）
    for spec in ("p:yupei_del0 posix_cpu_timer_del", "p:yupei_del72 posix_cpu_timer_del+72"):
        adb('shell', f'echo "{spec}" >> /sys/kernel/tracing/kprobe_events 2>/dev/null; true')
    # push fresh payload + verify
    adb('push', PAYLOAD, '/data/local/tmp/'+PBIN)
    adb('push', SU, '/data/local/tmp/su')
    adb('shell','chmod','755','/data/local/tmp/'+PBIN,'/data/local/tmp/su')
    r=adb('shell','md5sum','/data/local/tmp/'+PBIN)
    remote=(r.stdout.split() or [''])[0]
    if remote!=md5(PAYLOAD):
        print('hash mismatch',remote); return 'hash', log
    print(f'boot {n}: thermal={thermal()} start {time.strftime("%H:%M:%S")}', flush=True)
    with open(log,'w') as lf:
        p=subprocess.Popen([ADB,'shell',"cd /data/local/tmp && printf '/data/local/tmp/su --daemon\\nexit\\n' | ./"+PBIN+" --run"], stdout=lf, stderr=subprocess.STDOUT)
        t0=time.time(); result='timeout'
        while time.time()-t0<900:
            time.sleep(5)
            if p.poll() is not None:
                result='exit'
                break
            try: txt=open(log, errors='ignore').read()
            except: txt=''
            if 'TEMP_SU_DAEMON_STARTED' in txt: result='daemon'; break
            if 'MISC_BRIDGE_MISS_PRESERVE' in txt or 'BOOTID_WRITE_MISS' in txt: result='miss'; break
            st=adb('get-state', timeout=10)
            if st.returncode!=0 or st.stdout.strip()!='device':
                result='rebooted'; break
        try: p.kill()
        except: pass
    time.sleep(4)
    try: out=root_check()
    except Exception as e: out=''
    if 'uid=0' in out:
        print('ROOT_OK',n,out.splitlines()[:2],flush=True); return 'root', log
    print(f'boot {n}: {result} out={out.strip()[:60]!r}', flush=True)
    try: print('  ',open(log).read().strip().splitlines()[-1][:150])
    except: pass
    return result, log

if __name__=='__main__':
    N=int(sys.argv[1]) if len(sys.argv)>1 else 12
    for n in range(1,N+1):
        try:
            res,_=run_boot(n)
        except Exception as e:
            print('boot error',e); time.sleep(10); continue
        if res=='root':
            open('logs/ROOT_BOOT','w').write(str(n)); break
