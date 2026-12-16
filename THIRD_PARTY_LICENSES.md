# Third-Party Licenses & Open Source Attributions

Pocketfin is free software licensed under the **GNU General Public License v3.0 (GPLv3)**. See [`LICENSE`](LICENSE) for the complete license terms.

Pocketfin is based on [Fishbowl](https://github.com/Suz41/Fishbowl), copyright its contributors, under the same license.

The memory profile is adapted from [FinBowl](https://github.com/Suz41/FinBowl), copyright Sujal Achari and contributors, under the same license.

This document provides full attribution, licensing details, and source code disclosures for all open-source libraries, runtimes, and bundled binary components included in or interfaced with Pocketfin.

---

## 1. GPLv3 Section 6 — Corresponding Source Code Disclosure

In accordance with Section 6 of the GNU General Public License v3.0 (*Conveying Non-Source Forms*), Pocketfin provides open access to the Corresponding Source for all bundled pre-compiled object code and binary assets:

| Bundled Binary Component | Version / Build | Upstream Source Repository | Upstream License |
| :--- | :--- | :--- | :--- |
| **Jellyfin Media Server Core** | `12.3.0` (ARM64) | [jellyfin/jellyfin](https://github.com/jellyfin/jellyfin) | GNU GPLv3 |
| **Microsoft .NET Runtime Engine** | `10.0.12` and `9.0.19` (ARM64 Bionic) | [dotnet/runtime](https://github.com/dotnet/runtime) | MIT License |
| **Mono.Unix Native Library** | `7.1.0.256` (`libMono.Unix.so`, ARM64 Android, relinked for 16 KB pages with NDK r29 from `libMono.Unix.a` in NuGet `Openur.Mono.Unix`, SHA-256 `98aa20cc117abb3a01e039bad0efe9153b58b7837d200da2638fd3e0c104795b`) | [mono/mono.posix](https://github.com/mono/mono.posix) | MIT License |
| **libwebp** | `1.6.0` (ARM64 Android, 16 KB aligned, from Termux package `1.6.0.0.0.1+really1.6.0`) | [webmproject/libwebp](https://github.com/webmproject/libwebp) | BSD 3-Clause |
| **Jellyfin FFmpeg Engine** | `7.1.4-Jellyfin` (ARM64) | [jellyfin/jellyfin-ffmpeg](https://github.com/jellyfin/jellyfin-ffmpeg) | GNU GPLv3 / LGPLv3 |
| **SQLite3 Database Engine** | `3.53.4` (`libsqlite3.so`, `libe_sqlite3.so`) | [sqlite/sqlite](https://sqlite.org) | Public Domain |
| **Fontconfig Engine** | `2.15.0` (`libfontconfig.so`) | [fontconfig/fontconfig](https://gitlab.freedesktop.org/fontconfig/fontconfig) | MIT / Permissive |
| **FreeType Font Engine** | `2.13.2` (`libfreetype.so`) | [freetype/freetype](https://freetype.org) | FreeType License (FTL) |
| **OpenSSL Security Engine** | `3.x` (`libcrypto.so` / `libssl.so`) | [openssl/openssl](https://www.openssl.org) | Apache License 2.0 |
| **ICU Globalization Engine** | `78.3` | [unicode-org/icu](https://icu.unicode.org) | Unicode-DFS-2016 |
| **Termux Bootstrap Archive** | `2026.02.12-r1` (Android 7+) | [termux/termux-packages](https://github.com/termux/termux-packages) | GNU GPLv3 |
| **Apache Commons Compress** | `1.28.0` | [apache/commons-compress](https://github.com/apache/commons-compress) | Apache License 2.0 |
| **XZ for Java** | `1.12` | [tukaani-project/xz-java](https://tukaani.org/xz/java.html) | Public Domain |
| **Markwon Markdown Library** | `4.6.2` | [noties/Markwon](https://github.com/noties/Markwon) | Apache License 2.0 |

> **FFmpeg Compilation Notice:** The bundled mobile FFmpeg transcoding binary is compiled exclusively using free and open-source codecs and libraries. It is built **without** `--enable-nonfree` (such as Fraunhofer FDK AAC) to ensure full legal redistributability under GNU GPLv3 / LGPLv3.

---

## 2. Component Licensing & Copyright Notices

### Jellyfin Media Server Core
- **Copyright:** (c) 2018–2026 Jellyfin Contributors
- **License:** GNU General Public License v3.0 (GPLv3)
- **Website:** <https://jellyfin.org>
- **Notice:** Pocketfin is an independent, unofficial community project. It is not affiliated with, endorsed by, maintained by, or sponsored by the official Jellyfin Project.

### Termux Subsystems & Shared Libraries
- **Copyright:** (c) Fredrik Fornwall and Termux Contributors
- **License:** GNU General Public License v3.0 (GPLv3), with modules under MIT and Apache 2.0
- **Source:** <https://github.com/termux/termux-app>
- **Notice:** Pocketfin incorporates modified components from the Termux project for POSIX process management and terminal session handling. Termux is a trademark of its respective authors.

### Terminal Emulator for Android
- **Copyright:** (c) 2011–2016 Jack Palevich
- **License:** Apache License, Version 2.0
- **Source:** <https://github.com/jackpal/Android-Terminal-Emulator>

### libwebp

Copyright (c) 2010, Google Inc. All rights reserved.

Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:

- Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
- Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
- Neither the name of Google nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.

THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.

### Microsoft .NET Runtime
- **Copyright:** (c) .NET Foundation and Contributors
- **License:** MIT License
- **Source:** <https://github.com/dotnet/runtime>

### SQLite
- **Author:** D. Richard Hipp and the SQLite Development Team
- **License:** Public Domain
- **Source:** <https://www.sqlite.org>
- All code and documentation in SQLite have been dedicated to the public domain by the authors.

### OpenSSL Toolkit
- **Copyright:** (c) 1998–2026 The OpenSSL Project Authors
- **License:** Apache License, Version 2.0
- **Source:** <https://www.openssl.org>

### FreeType Project
- **Copyright:** (c) 1996–2002, 2006 David Turner, Robert Wilhelm, Werner Lemberg
- **License:** The FreeType Project LICENSE (FTL) / GNU GPLv2
- **Source:** <https://freetype.org>

### Fontconfig
- **Copyright:** (c) 2000, 2001, 2002, 2003, 2004 Keith Packard, (c) 2005 Patrick Lam, (c) 2009 Roozbeh Pournader
- **License:** MIT / Permissive License
- **Source:** <https://gitlab.freedesktop.org/fontconfig/fontconfig>

### Apache Commons Compress
- **Copyright:** (c) 2002–2026 The Apache Software Foundation
- **License:** Apache License, Version 2.0
- **Source:** <https://github.com/apache/commons-compress>

### XZ for Java
- **Author:** Lasse Collin and Igor Pavlov
- **License:** Public Domain
- **Source:** <https://tukaani.org/xz/java.html>

### Markwon
- **Copyright:** (c) 2017 Dimitry Ivanov (noties)
- **License:** Apache License, Version 2.0
- **Source:** <https://github.com/noties/Markwon>

### Google Guava
- **Copyright:** (c) The Guava Authors
- **License:** Apache License, Version 2.0
- **Source:** <https://github.com/google/guava>

### AndroidX & Android Open Source Project (AOSP)
- **Copyright:** (c) The Android Open Source Project
- **License:** Apache License, Version 2.0
- **Source:** <https://android.googlesource.com>

---

## 3. Trademark Disclaimers

- **Jellyfin:** "Jellyfin" is a trademark of the Jellyfin Project. Any use of the Jellyfin name within Pocketfin is solely for descriptive purposes to indicate software compatibility and interoperability under nominative fair use.
- **Termux:** "Termux" is a trademark of the Termux Project. Pocketfin is an independent derivative work not affiliated with or endorsed by Termux.
- **Android, Google Play:** Android is a trademark of Google LLC.
- All other trademarks and registered trademarks are the property of their respective owners.

---

## 4. Disclaimer of Warranty & Limitation of Liability

THERE IS NO WARRANTY FOR THE PROGRAM, TO THE EXTENT PERMITTED BY APPLICABLE LAW. EXCEPT WHEN OTHERWISE STATED IN WRITING THE COPYRIGHT HOLDERS AND/OR OTHER PARTIES PROVIDE THE PROGRAM "AS IS" WITHOUT WARRANTY OF ANY KIND, EITHER EXPRESSED OR IMPLIED, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE. THE ENTIRE RISK AS TO THE QUALITY AND PERFORMANCE OF THE PROGRAM IS WITH YOU. SHOULD THE PROGRAM PROVE DEFECTIVE, YOU ASSUME THE COST OF ALL NECESSARY SERVICING, REPAIR OR CORRECTION.

IN NO EVENT UNLESS REQUIRED BY APPLICABLE LAW OR AGREED TO IN WRITING WILL ANY COPYRIGHT HOLDER, OR ANY OTHER PARTY WHO MODIFIES AND/OR CONVEYS THE PROGRAM AS PERMITTED ABOVE, BE LIABLE TO YOU FOR DAMAGES, INCLUDING ANY GENERAL, SPECIAL, INCIDENTAL OR CONSEQUENTIAL DAMAGES ARISING OUT OF THE USE OR INABILITY TO USE THE PROGRAM (INCLUDING BUT NOT LIMITED TO LOSS OF DATA OR DATA BEING RENDERED INACCURATE OR LOSSES SUSTAINED BY YOU OR THIRD PARTIES OR A FAILURE OF THE PROGRAM TO OPERATE WITH ANY OTHER PROGRAMS), EVEN IF SUCH HOLDER OR OTHER PARTY HAS BEEN ADVISED OF THE POSSIBILITY OF SUCH DAMAGES.

---

## 5. Lawful Media & Anti-Piracy Policy

Pocketfin is an open-source Android hosting environment designed exclusively for private homelab infrastructure and personal media server administration.

- Pocketfin does not host, stream, distribute, or index any copyrighted content, torrents, magnet links, or proprietary media streams.
- The project maintainers expressly disclaim any and all liability for unauthorized or illegal use of this software. End users are solely responsible for ensuring that their use of Pocketfin complies with all relevant local, national, and international copyright and telecommunications laws.

---

## 6. AI-Assisted Development Disclosure

In accordance with open-source development transparency standards:
- Pocketfin is developed with the help of AI tools, as was the Fishbowl code it started from.
- All AI-assisted contributions undergo human review, static code analysis, automated unit testing, and empirical verification on physical Android hardware before deployment.
