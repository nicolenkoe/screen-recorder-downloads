# Windows 3.1.3

This version uses the FFmpeg child process for all in-app video preview, bypassing in-process Media Foundation codecs. Decoder faults are contained in the child process. Preview is silent; Open externally remains available for full playback with sound. Recorded files retain their original audio.

On launch the application copies itself to the per-user ScreenRecorder/Installed directory and creates a desktop shortcut using the Windows known desktop folder. Each new downloaded build updates the shortcut on first launch. Starting an older build with this feature cannot redirect the shortcut to an older installed version. No administrator access is required. This is not a network updater: a new release must still be downloaded and launched once.

A small last-crash.txt file under LocalAppData/ScreenRecorder stores the exception code and module offset if an unhandled native exception occurs. It contains no video bytes and is not uploaded automatically.

Native Windows runtime checks passed before publication:

1. Desktop shortcut and persistent installed EXE created.
2. Three gallery open/select/play/pause/close cycles using short H.264/AAC fixtures.
3. Actual screen capture, stop, save, automatic opening and playback of the fresh recording.
4. Independent successful FFmpeg decode of the saved MP4.
5. Clean application exit.
6. Move the downloaded EXE, activate the actual desktop .lnk, verify that the application opens and exits cleanly.

Evidence: https://github.com/nicolenkoe/screen-recorder-downloads/actions/runs/47571398974

The user's particular failing recording was not provided and has not been tested. These results validate the Windows runner scenario, not every file or physical PC.

Downloaded published EXE SHA-256: 572295bc989f09ade6108e9cd87be4416fdede095fea07b51a749fed1d3a533a (matches GitHub).
