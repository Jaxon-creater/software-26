#!/usr/bin/env python3
"""本地开发进程管理。只停止由本脚本创建并校验过命令的进程组。"""
import argparse, json, os, signal, socket, subprocess, sys, time, urllib.request
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]
RUN=ROOT/'.run'
SERVICES=[('d','common-d',8080),('m1','m1-reservation',8081),('m2','m2-room-approval',8082),('m3','m3-repair',8083)]
def free(port):
    with socket.socket() as s: return s.connect_ex(('127.0.0.1',port))!=0
def wait(url,proc,log):
    for _ in range(90):
        if proc.poll() is not None: raise RuntimeError(f'进程退出，请查看 {log}')
        try:
            with urllib.request.urlopen(url,timeout=2) as response:
                if response.status==200:return
        except Exception: pass
        time.sleep(1)
    raise RuntimeError(f'启动超时，请查看 {log}')
def start(no_build):
    RUN.mkdir(exist_ok=True);(RUN/'logs').mkdir(exist_ok=True);(RUN/'db').mkdir(exist_ok=True)
    if (RUN/'processes.json').exists(): raise RuntimeError('已有进程记录，请先运行 status 或 stop')
    for port in [8080,8081,8082,8083,5173]:
        if not free(port):raise RuntimeError(f'端口 {port} 已被占用；不会终止其他程序')
    if not no_build:
        subprocess.run(['./mvnw','-q','-Dmaven.repo.local=.cache/m2','-DskipTests','package'],cwd=ROOT,check=True)
        subprocess.run(['npm','ci','--no-audit','--no-fund'],cwd=ROOT/'apps/web',check=True)
    records=[]
    try:
        for name,artifact,port in SERVICES:
            log=RUN/'logs'/f'{name}.log'
            env={**os.environ,'SERVER_ADDRESS':'127.0.0.1','SPRING_PROFILES_ACTIVE':'dev'}
            with log.open('ab') as stream:
                p=subprocess.Popen(['java','-Xmx256m','-jar',f'apps/{artifact}/target/{artifact}-1.0.0.jar'],cwd=ROOT,env=env,stdout=stream,stderr=subprocess.STDOUT,start_new_session=True)
            records.append({'pid':p.pid,'name':name,'marker':f'{artifact}-1.0.0.jar','port':port})
            (RUN/'processes.json').write_text(json.dumps(records))
            wait(f'http://127.0.0.1:{port}/health',p,log);print(f'{name} 已启动：http://127.0.0.1:{port}',flush=True)
        log=RUN/'logs/web.log'
        with log.open('ab') as stream:p=subprocess.Popen(['npm','run','dev'],cwd=ROOT/'apps/web',stdout=stream,stderr=subprocess.STDOUT,start_new_session=True)
        records.append({'pid':p.pid,'name':'web','marker':'npm run dev','port':5173});(RUN/'processes.json').write_text(json.dumps(records))
        wait('http://127.0.0.1:5173',p,log);print('前端：http://127.0.0.1:5173\n本地演示账号 student / Campus2026!；管理账号 admin / Campus2026!',flush=True)
    except Exception:
        stop();raise
def stop():
    file=RUN/'processes.json'
    if not file.exists(): print('没有本项目的进程记录');return
    records=json.loads(file.read_text())
    for item in reversed(records):
        result=subprocess.run(['ps','-p',str(item['pid']),'-o','command='],capture_output=True,text=True)
        if item['marker'] in result.stdout:
            try:os.killpg(item['pid'],signal.SIGTERM)
            except ProcessLookupError:pass
            print(f"已停止 {item['name']}")
    for _ in range(60):
        if all(free(item['port']) for item in records):break
        time.sleep(0.25)
    else:raise RuntimeError('部分端口仍占用，保留进程记录以供检查')
    file.unlink()
def status():
    file=RUN/'processes.json'
    if not file.exists(): print('没有运行记录');return
    for x in json.loads(file.read_text()): print(x['name'], '运行中' if not free(x['port']) else '未监听',x['port'])
if __name__=='__main__':
    parser=argparse.ArgumentParser();parser.add_argument('command',choices=['start','stop','status']);parser.add_argument('--no-build',action='store_true');args=parser.parse_args()
    try: start(args.no_build) if args.command=='start' else stop() if args.command=='stop' else status()
    except Exception as e:print(str(e),file=sys.stderr);sys.exit(1)
