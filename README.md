<p align="center">
  <img src="docs/favicon.svg" width="128" alt="Loq icon">
</p>

<h1 align="center">Loq</h1>

<p align="center">
  <b>Trackers, redacted.</b><br>
  A tracker and malware blocker for Android.
</p>

<p align="center">
  <a href="https://dennistimmermann.github.io/loq/">Website</a> ·
  <a href="https://github.com/dennistimmermann/loq/releases/latest">Download</a> ·
  <a href="https://github.com/dennistimmermann/loq/issues">Issues</a>
</p>

Before an app or a web page can connect to a site, your phone asks for the site's address by name. Loq checks every name
against your block lists, on the phone, and blocks the ones on them. Everything else connects as usual.

## Features

- **Block lists**: HaGeZi Light is on from the start; HaGeZi Normal, Pro and Threat Intelligence Feeds, OISD big and
  StevenBlack unified are a tap away, and any other list can be added by its web address. Updated once a day while Loq is on
- **Your domains**: allow or block single domains, ahead of every list
- **Excluded apps**: apps Loq leaves alone
- **Activity**: how many lookups were blocked today, and which names most often and most recently
- **Quick Settings tile** and **Always-on VPN** support
- **No account, no analytics**: the only thing Loq downloads itself is its block lists

## Install

Download the APK from the [latest release](https://github.com/dennistimmermann/loq/releases/latest) and open it on a phone
with Android 14 or later. Android asks you to allow installs from your browser or Files app first.

## How it works

Loq is a local DNS filter. It uses Android's VPN feature to receive only the phone's DNS lookups; all other traffic goes
around it, and there is no server behind it. Blocked names are answered with 0.0.0.0; the others go to Android's resolver on
the real network. Android runs one VPN at a time, so Loq can't run beside another VPN app, and Private DNS set to a provider goes
around it.

## Building

Requires JDK 17 or later and the Android SDK with platform 37.2.

```sh
git clone https://github.com/dennistimmermann/loq.git
cd loq
./gradlew assembleDebug
```

`tools/build.sh` runs the unit tests and the build on a remote machine over ssh. The website is in `docs/`;
`node tools/site-check.mjs` checks it.

## Credits

The block lists are made by their maintainers: [HaGeZi](https://github.com/hagezi/dns-blocklists),
[OISD](https://oisd.nl) and [StevenBlack](https://github.com/StevenBlack/hosts). Icons are
[Material Symbols](https://fonts.google.com/icons) by Google (Apache 2.0). The fonts and libraries are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

[MIT](LICENSE) © 2026 Dennis Timmermann
