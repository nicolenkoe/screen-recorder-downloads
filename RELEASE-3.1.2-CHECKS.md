# Windows 3.1.2 gallery stability update

The user's crash while opening a freshly recorded video was not reproduced by the initial general gallery test on Windows 3.1.1. Code review did find unsafe helper-process handle inheritance and a preview-thread cleanup race, which are corrected here. This release does not claim that every possible codec, file or graphics-driver failure is resolved.

Changes:

- FFmpeg capture, preview, thumbnail, probe and export helpers inherit only their explicitly assigned input/output/error handles, preventing concurrent helpers from keeping each other's pipe writers open.
- Preview shutdown cancels synchronous reading and joins the worker before closing/replacing its resources.
- Invalid/unreadable video is rejected before creating the Media Foundation player.
- Publication now depends on a native Windows runtime test, rather than compilation alone.

Native Windows GitHub runner validation, in order:

1. Open gallery and close it with no videos.
2. Generate short H.264/AAC fixtures of 0.4, 2 and 6 seconds.
3. Three gallery open/close cycles, each selecting five videos and issuing play/pause commands. App remained alive and responsive.
4. Capture the runner desktop with the actual application, stop, save and automatically open the fresh recording.
5. Independently decode the saved MP4 with FFmpeg successfully; issue playback and close the gallery.
6. Close the main application and verify a clean exit code.
7. Publish the release only after the native test succeeds. Source: 255362f18029e1873da259f3abf362e2877644c0.

Evidence: https://github.com/nicolenkoe/screen-recorder-downloads/actions/runs/47563357882

This covers the Windows runner environment, not the user's exact file, codecs, display driver or audio hardware. If a failure persists, the affected video and Windows crash event details are needed to reproduce it.
