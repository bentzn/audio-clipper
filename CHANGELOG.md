# Changelog

Author Claude/bentzn

## 0.1.0 - 2026-12-04

First release.

- Swing GUI that clips an audio file to length on both ends: open a file,
  set Start and Stop, save the part in between as a new MP3.
- Input MP3 and MP4, output MP3. An MP3 source is stream-copied without
  quality loss, cut at the nearest MP3 frame (about 26 ms); an MP4 source is
  converted with LAME (VBR, about 190 kbit/s).
- Time ruler and combined waveform with green Start and red Stop markers:
  drag to select, drag a marker to move it, click to move the nearer marker.
- Start, Current time and Stop can be typed as h:mm:ss.mmm, m:ss.mmm or
  seconds.
- Transport: Play, Pause, Stop, Back and Forward 1 s (repeating while held);
  keys Space, Left and Right.
- Requires Java 21 and the system's ffmpeg on the PATH.
