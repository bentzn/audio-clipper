# Security policy

Author Claude/bentzn

## Supported versions

Only the latest release receives fixes.

## Reporting a vulnerability

Report it privately through this repository's private vulnerability
reporting (Security, Report a vulnerability). Do not open a public issue.
Include the version, the steps to reproduce and, when it concerns a file,
the file or a description of it.

## Scope

AudioClipper decodes and encodes audio by running the system's ffmpeg as a
separate process on files the operator chooses. A vulnerability in ffmpeg
itself belongs to the ffmpeg project; keep ffmpeg updated through the
operating system's package manager.
