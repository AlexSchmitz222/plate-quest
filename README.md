<img src="docs/logo.svg" alt="" width="96" align="right">

# Plate Quest

*German name: Kennzeichenatlas.* Collect the origin codes of licence plates you spot on the
road, track your progress per country and region, and enter finds by voice through Android
Auto while driving. Fully offline: no account, no backend, no internet permission.

Status: early development. The platform-independent core (`core/`) and a first app screen
(`app/`) exist; country packs and Android Auto are still missing.

## Development

Needs JDK 21 and the Android SDK (platform 37.2).

```
tools/build.sh test    # unit tests of the core
tools/build.sh debug   # tests and debug APK
```

## License

GPL-2.0-or-later, see [LICENSE](LICENSE). The logo is drawn in the style of the Material
Design Icons by [Pictogrammers](https://pictogrammers.com/library/mdi/) (Apache-2.0).
