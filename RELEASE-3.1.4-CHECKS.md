# Windows 3.1.4: editor scale and exports for upload

The editor now applies the shared UI scale and exposes a Scale button. Its Save button, quality selector, estimated size and optional split control remain pinned at the bottom. Other editing controls scroll when needed.

Export choices include automatic 720p up to 32 MB, high/original, normal/original, compact 720p, and 480p/360p/240p up to 32 MB. Resolution is capped without upscaling. Estimates are approximate. Target-limited output is checked against 32,000,000 bytes before copying to the gallery. If oversized, encoding retries with a lower bitrate up to three times. If it cannot meet the limit, no oversized single-file output is delivered and the source is preserved.

Optional split mode re-encodes with bounded bitrate and forced segment keyframes to independently playable numbered MP4 parts. Every part is checked before copying. The 32 MB cap is decimal, which is below a 32 MiB upload cap. It is not a raw binary split. Original videos remain unchanged. Disk/write/encoder failures are reported rather than silently claiming success.

Native Windows validation (run 47573859757):

1. Shared scale command changes editor width at 75% and restores 100%.
2. Save button remains inside the client area.
3. Export a selected test video in the <=32 MB mode. Actual result: 4,246,678 bytes; independently decoded successfully.
4. Split a longer video into at least two parts. Every part is nonempty, <=32,000,000 bytes, and independently decodes successfully.
5. Repeated gallery open/play/pause/select/close cycles pass.
6. Actual desktop recording, stop, save, open fresh MP4 and independent decode pass.
7. Clean application exit and actual desktop shortcut activation after moving the original download pass.

Evidence: https://github.com/nicolenkoe/screen-recorder-downloads/actions/runs/47573859757

Local FFmpeg scaled-graph check: a 1280x1080 H.264/AAC source produced a playable 852x720 two-second MP4. Codec and duration/planner regression checks passed.

Released EXE SHA-256: caec84959b03234bdfb452dbdef7f02f0ddab64655a44bc118a98e796512b5cd (downloaded and matched against GitHub).
