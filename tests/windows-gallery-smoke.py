"""Exercise the actual native gallery on a Windows runner; no external UI packages."""
import ctypes as C, ctypes.wintypes as W, subprocess as S, time, pathlib, os, sys
u=C.WinDLL('user32',use_last_error=True);k=C.WinDLL('kernel32',use_last_error=True)
u.FindWindowW.argtypes=[W.LPCWSTR,W.LPCWSTR];u.FindWindowW.restype=W.HWND
u.GetDlgItem.argtypes=[W.HWND,C.c_int];u.GetDlgItem.restype=W.HWND
u.SendMessageW.argtypes=[W.HWND,W.UINT,W.WPARAM,W.LPARAM];u.SendMessageW.restype=W.LPARAM
u.PostMessageW.argtypes=[W.HWND,W.UINT,W.WPARAM,W.LPARAM]
k.OpenProcess.argtypes=[W.DWORD,W.BOOL,W.DWORD];k.OpenProcess.restype=W.HANDLE
k.VirtualAllocEx.argtypes=[W.HANDLE,C.c_void_p,C.c_size_t,W.DWORD,W.DWORD];k.VirtualAllocEx.restype=C.c_void_p
k.WriteProcessMemory.argtypes=[W.HANDLE,C.c_void_p,C.c_void_p,C.c_size_t,C.c_void_p]
k.VirtualFreeEx.argtypes=[W.HANDLE,C.c_void_p,C.c_size_t,W.DWORD];k.CloseHandle.argtypes=[W.HANDLE]
u.SendMessageTimeoutW.argtypes=[W.HWND,W.UINT,W.WPARAM,W.LPARAM,W.UINT,W.UINT,C.POINTER(C.c_size_t)];u.SendMessageTimeoutW.restype=W.LPARAM
def send(h,m,w,l):
 result=C.c_size_t();assert u.SendMessageTimeoutW(h,m,w,l,2,5000,C.byref(result)), f'UI timeout, message {m:#x}'
 return result.value
class Item(C.Structure):
 _fields_=[('mask',W.UINT),('iItem',C.c_int),('iSubItem',C.c_int),('state',W.UINT),('stateMask',W.UINT),('pszText',C.c_void_p),('cchTextMax',C.c_int),('iImage',C.c_int),('lParam',W.LPARAM),('iIndent',C.c_int),('iGroupId',C.c_int),('cColumns',W.UINT),('puColumns',C.c_void_p),('piColFmt',C.c_void_p),('iGroup',C.c_int)]
k.SetErrorMode(0x0002|0x8000)
p=S.Popen([sys.argv[1]])
def alive():
 assert p.poll() is None, f'app exited: {p.returncode:#x}'
def wait(fn,seconds=25):
 end=time.monotonic()+seconds
 while time.monotonic()<end:
  alive();v=fn()
  if v:return v
  time.sleep(.1)
 raise AssertionError('window/control did not respond')
def msg(h,cmd):u.PostMessageW(h,0x111,cmd,0)
def select(h,index):
 pid=W.DWORD();u.GetWindowThreadProcessId(h,C.byref(pid));ph=k.OpenProcess(0x38,False,pid.value);assert ph
 mem=k.VirtualAllocEx(ph,None,C.sizeof(Item),0x3000,4);assert mem
 try:
  for i,state in [(-1,0),(index,3)]:
   item=Item();item.state=state;item.stateMask=3;assert k.WriteProcessMemory(ph,mem,C.byref(item),C.sizeof(item),None);send(h,0x102b,i,mem)
 finally:k.VirtualFreeEx(ph,mem,0,0x8000);k.CloseHandle(ph)
try:
 main=wait(lambda:u.FindWindowW('ScreenRecorderNative',None))
 import winreg
 with winreg.OpenKey(winreg.HKEY_CURRENT_USER,r'Software\ScreenRecorder') as key:installed=pathlib.Path(winreg.QueryValueEx(key,'InstallPath')[0])
 with winreg.OpenKey(winreg.HKEY_CURRENT_USER,r'Software\Microsoft\Windows\CurrentVersion\Explorer\User Shell Folders') as key:desktop=pathlib.Path(os.path.expandvars(winreg.QueryValueEx(key,'Desktop')[0]))
 link=desktop/'Запись экрана.lnk';assert installed.is_file() and link.is_file();os.environ['RECORDER_TEST_LINK']=str(link)
 raw=link.read_bytes();print('LNK header/size:',raw[:76].hex(),len(raw),'contains target:',str(installed).encode('utf-16le') in raw,str(installed).encode('ascii') in raw,flush=True)
 target=S.check_output(['pwsh','-NoProfile','-Command',"$shell=New-Object -ComObject WScript.Shell; $shortcut=$shell.CreateShortcut($env:RECORDER_TEST_LINK); [Console]::WriteLine($shortcut.TargetPath)"],text=True).strip();print('Shortcut target:',repr(target),'installed:',repr(str(installed)),flush=True);assert os.path.samefile(target,installed), (target,str(installed))
 print('PASS: desktop shortcut resolves to persistent installed EXE',flush=True)
 msg(main,3);g=wait(lambda:u.FindWindowW('RecorderGallery',None));time.sleep(.5);u.PostMessageW(g,0x10,0,0);wait(lambda:not u.FindWindowW('RecorderGallery',None))
 ff=pathlib.Path(os.environ['LOCALAPPDATA'])/'ScreenRecorder/ffmpeg-7.1-bundled.exe';folder=pathlib.Path(os.environ['USERPROFILE'])/'Videos/ScreenRecorder';folder.mkdir(parents=True,exist_ok=True)
 for i,d in enumerate([.4,2,6]):S.run([str(ff),'-v','error','-y','-f','lavfi','-i','testsrc2=size=320x180:rate=15','-f','lavfi','-i','sine=frequency=440:sample_rate=48000','-t',str(d),'-c:v','libx264','-threads','2','-pix_fmt','yuv420p','-c:a','aac',str(folder/f'fixture_{i}.mp4')],check=True)
 for cycle in range(3):
  msg(main,3);g=wait(lambda:u.FindWindowW('RecorderGallery',None));lst=wait(lambda:u.GetDlgItem(g,101));wait(lambda:send(lst,0x1004,0,0)>=3)
  for i in [0,1,2,1,0]:
   select(lst,i);time.sleep(.8);alive();msg(g,102);time.sleep(.5);alive();msg(g,102)
  u.PostMessageW(g,0x10,0,0);wait(lambda:not u.FindWindowW('RecorderGallery',None));print('PASS: gallery open/select/play/pause/close cycle',cycle,flush=True)
 # Exercise a freshly recorded file, including automatic gallery opening.
 for source in [4,5]:send(u.GetDlgItem(main,source),0x00f1,0,0)
 before=set(folder.glob('*.mp4'));msg(main,23);time.sleep(.2);msg(main,1)
 deadline=time.monotonic()+15
 while time.monotonic()<deadline:
  alive();dialog=u.FindWindowW('#32770','Индикаторы записи')
  if dialog:msg(dialog,1)
  time.sleep(.2)
 msg(main,2);wait(lambda:bool(set(folder.glob('*.mp4'))-before),40)
 new=next(iter(set(folder.glob('*.mp4'))-before));g=wait(lambda:u.FindWindowW('RecorderGallery',None));time.sleep(1);alive()
 S.run([str(ff),'-v','error','-i',str(new),'-f','null','-'],check=True,timeout=20)
 msg(g,102);time.sleep(1);alive();u.PostMessageW(g,0x10,0,0);wait(lambda:not u.FindWindowW('RecorderGallery',None));print('PASS: record screen, save playable MP4, open/play fresh recording, close gallery',flush=True)
 u.PostMessageW(main,0x10,0,0);p.wait(timeout=15);assert p.returncode==0;print('PASS: application exits cleanly',flush=True)
 source=pathlib.Path(sys.argv[1]);moved=source.with_suffix('.download-disabled');source.rename(moved)
 try:
  p=S.Popen([str(installed)]);main=wait(lambda:u.FindWindowW('ScreenRecorderNative',None));u.PostMessageW(main,0x10,0,0);p.wait(timeout=15);assert p.returncode==0;print('PASS: installed shortcut target launches after downloaded EXE is moved',flush=True)
 finally:moved.rename(source)
finally:
 if p.poll() is None:p.kill()
