#ifndef RECORDER_DESKTOP_SHORTCUT_H
#define RECORDER_DESKTOP_SHORTCUT_H
#include <winver.h>
static unsigned long long appFileVersion(const wchar_t *path){
 DWORD ignored=0,n=GetFileVersionInfoSizeW(path,&ignored);if(!n||n>1048576)return 0;void *data=HeapAlloc(GetProcessHeap(),0,n);if(!data)return 0;VS_FIXEDFILEINFO *v=NULL;UINT bytes=0;unsigned long long result=0;
 if(GetFileVersionInfoW(path,0,n,data)&&VerQueryValueW(data,L"\\",(void**)&v,&bytes)&&bytes>=sizeof(*v)&&v->dwSignature==0xfeef04bd)result=((unsigned long long)v->dwFileVersionMS<<32)|v->dwFileVersionLS;HeapFree(GetProcessHeap(),0,data);return result;
}
static void appDesktopShortcut(void){
 wchar_t self[4096],installed[4096],folder[4096],saved[4096]=L"",link[4096];DWORD n=GetModuleFileNameW(NULL,self,4096);if(!n||n>=4096)return;
 HKEY key=NULL;DWORD type=0,size=sizeof(saved);if(RegOpenKeyExW(HKEY_CURRENT_USER,L"Software\\ScreenRecorder",0,KEY_READ,&key)==ERROR_SUCCESS){RegQueryValueExW(key,L"InstallPath",NULL,&type,(BYTE*)saved,&size);RegCloseKey(key);saved[4095]=0;if(type!=REG_SZ)saved[0]=0;}
 unsigned long long current=appFileVersion(self);if(!current)return;
 swprintf(folder,4096,L"%ls\\Installed",appDir);CreateDirectoryW(folder,NULL);
 swprintf(installed,4096,L"%ls\\ScreenRecorder-%u.%u.%u.exe",folder,(unsigned)(current>>48),(unsigned)((current>>32)&65535),(unsigned)((current>>16)&65535));
 if(saved[0]&&appFileVersion(saved)>current)wcscpy(installed,saved);
 else if(_wcsicmp(self,installed)&&appFileVersion(installed)!=current){
  wchar_t tmp[4096];swprintf(tmp,4096,L"%ls.%lu.tmp",installed,GetCurrentProcessId());if(!CopyFileW(self,tmp,FALSE))return;if(!MoveFileExW(tmp,installed,MOVEFILE_REPLACE_EXISTING|MOVEFILE_WRITE_THROUGH)){DeleteFileW(tmp);return;}
 }
 if(!appFileVersion(installed))return;
 PWSTR desktop=NULL;if(FAILED(SHGetKnownFolderPath(&FOLDERID_Desktop,0,NULL,&desktop)))return;swprintf(link,4096,L"%ls\\Запись экрана.lnk",desktop);CoTaskMemFree(desktop);
 IShellLinkW *shell=NULL;HRESULT hr=CoCreateInstance(&CLSID_ShellLink,NULL,CLSCTX_INPROC_SERVER,&IID_IShellLinkW,(void**)&shell);if(FAILED(hr))return;
 hr=IShellLinkW_SetPath(shell,installed);if(SUCCEEDED(hr))hr=IShellLinkW_SetWorkingDirectory(shell,folder);if(SUCCEEDED(hr))hr=IShellLinkW_SetIconLocation(shell,installed,0);IShellLinkW_SetDescription(shell,L"Запись экрана — последняя запущенная установленная версия");
 IPersistFile *persist=NULL;if(SUCCEEDED(hr))hr=IShellLinkW_QueryInterface(shell,&IID_IPersistFile,(void**)&persist);if(SUCCEEDED(hr)){hr=IPersistFile_Save(persist,link,TRUE);IPersistFile_Release(persist);}IShellLinkW_Release(shell);
 if(SUCCEEDED(hr)&&RegCreateKeyExW(HKEY_CURRENT_USER,L"Software\\ScreenRecorder",0,NULL,0,KEY_WRITE,NULL,&key,NULL)==ERROR_SUCCESS){RegSetValueExW(key,L"InstallPath",0,REG_SZ,(const BYTE*)installed,(DWORD)((wcslen(installed)+1)*sizeof(wchar_t)));RegCloseKey(key);}
}
#endif
