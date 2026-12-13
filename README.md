<img src="docs/logo.svg" alt="" width="96" align="right">

# Plate Quest

*German name: Kennzeichenatlas.* Collect the origin codes of licence plates you spot on the
road, track your progress per country and region, and enter finds by voice through Android
Auto while driving. Fully offline: no account, no backend, no internet permission.

Status: early development. Only the platform-independent core (`core/`, the plate parser) exists so far.

## Development

Needs JDK 21. Android SDK is only required once the `app` module exists.

```
tools/build.sh test
```

## License

GPL-2.0-or-later, see [LICENSE](LICENSE). The logo is drawn in the style of the Material
Design Icons by [Pictogrammers](https://pictogrammers.com/library/mdi/) (Apache-2.0).
