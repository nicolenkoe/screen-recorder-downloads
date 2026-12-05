# Windows 3.1.6: measured size, adaptive quality and small scales

Final behavior:

- Shared scale choices now include 60% and 90%. Editor controls use minimum native heights and adaptive gaps. Thumbnail images, icon spacing and timeline annotations follow scale.
- Size is no longer guessed from a nominal bitrate. Calculate size encodes the actual selected ranges and measures the finished MP4. The UI shows Windows-style MB and exact bytes.
- Save copies that calculated file without re-encoding. Editing the input, ranges or export choices invalidates the cache; ordinary playback-clock updates do not.
- Single-file <=32 MB mode searches for a higher-quality H.264 encode that fits, using actual output sizes. Its CRF search range is 1–46 with up to eight attempts. It does not pad simple videos to the limit. The strict cap remains 32,000,000 bytes. Complex clips may require multiple encoding passes; a smaller resolution or multipart mode may be necessary if no candidate fits.
- Original-resolution and other export modes can also calculate their actual size. Only explicitly limited modes promise the upload cap.
- Multipart mode continues to verify each independently playable MP4 against the byte cap.

Checks in order:

1. Native Windows layout: 25%, 50%, 60%, 75%, 90%, 100%. Editor footer and library groups do not overlap; main capture/audio/button groups do not overlap; Save stays inside the client area.
2. Native Calculate size: finished file measured at 3,174,947 bytes; displayed size matches the encoded bytes.
3. Native Save: output matches the calculated file byte-for-byte, demonstrating no second encode.
4. Independent successful decode of the saved MP4 and verification of the <=32,000,000-byte cap.
5. Multipart export: at least two independently decodable, nonempty files, each <=32,000,000 bytes.
6. Repeated gallery selection/play/pause/close, actual desktop recording and fresh-video opening, clean exit, desktop shortcut activation after moving the original download.
7. Downloaded release size, SHA-256 and embedded version checked. SHA-256: 04b6e1be11889834cfea3566cba7e1cdc0e2db04afc5825b851d59afba2b4674.

Native validation: https://github.com/nicolenkoe/screen-recorder-downloads/actions/runs/47580216555

Local codec checks confirmed the high-quality CRF 1 candidate remains H.264 High with yuv420p. A separate synthetic comparison confirmed that lower-CRF encoding retained higher SSIM than the standard candidate. These tests do not establish perceptual quality on the user's particular video, which was not supplied.
