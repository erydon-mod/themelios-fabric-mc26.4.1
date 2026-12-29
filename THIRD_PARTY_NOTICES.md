# Third-party notices for the source repository

Themelios' own code, original assets and documentation remain covered by
[Oliver's restricted licence](LICENSE). Separately licensed material retains
its original terms.

## Gradle wrapper and launcher scripts

- Project: Gradle, by the Gradle original authors and contributors.
- Repository paths: `gradle/wrapper/gradle-wrapper.jar`, `gradlew` and
  `gradlew.bat`.
- Licence: Apache License 2.0, with the upstream licence and accompanying
  component conditions retained in
  [licenses/gradle-wrapper/LICENSE](licenses/gradle-wrapper/LICENSE).
- Launcher copyright notices, retained in the scripts: Copyright 2015
  the original authors (`gradlew`); Copyright 2015 the original author or
  authors (`gradlew.bat`).
- Wrapper entrypoint source copyright: Copyright 2007 the original author
  or authors.

The checked-in wrapper JAR is byte-identical to the official Gradle 9.6.1
wrapper JAR. Its SHA-256 is:

```text
497c8c2a7e5031f6aa847f88104aa80a93532ec32ee17bdb8d1d2f67a194a9c7
```

Provenance and licence sources:

- [Official Gradle wrapper checksum reference](https://gradle.org/release-checksums/)
- [Checksum-identical upstream wrapper JAR](https://github.com/gradle/gradle/blob/v9.6.1/gradle/wrapper/gradle-wrapper.jar)
- [Corresponding wrapper entrypoint source](https://github.com/gradle/gradle/blob/v9.6.1/platforms/core-runtime/wrapper-main/src/main/java/org/gradle/wrapper/GradleWrapperMain.java)
- [Unmodified upstream licence file](https://github.com/gradle/gradle/blob/v9.6.1/LICENSE)

The local licence copy retains the complete upstream file, including its
distribution-wide component conditions. Each component's terms apply to that
component. Its SHA-256 is:

```text
bb36a3818cbf1f90a76585ab9e9661cccde459c97458c4bfd0939e4502353fd0
```

`gradle/wrapper/gradle-wrapper.properties` selects Gradle 9.9.0 as the downloaded
build runtime. The wrapper JAR provenance above describes the checked-in
launcher binary separately from that configured runtime. The wrapper JAR is
unmodified, and the launcher scripts retain their upstream copyright and
licence headers. This build tooling is distributed with the source repository;
it is not bundled in Themelios' mod JAR.

## Branding

[BRANDING.md](BRANDING.md) records the Portorium artwork provenance and the
Cinzel rendered-lettering attribution. These notices do not change the
licences of Themelios' own code or assets.

## Cinzel settings font

- Component: Cinzel Regular, version 2.000, unmodified.
- Designer: Natanael Gama; copyright 2020 The Cinzel Project Authors.
- Source: <https://github.com/NDISCOVER/Cinzel>.
- Runtime path: `src/main/resources/assets/themelios/font/cinzel.ttf`.
- Licence: SIL Open Font License 1.1, with the full copyright and licence text at
  [src/main/resources/assets/themelios/font/OFL-1.1.txt](src/main/resources/assets/themelios/font/OFL-1.1.txt).

This runtime font is separate from the rendered lettering in the existing
branding images. Shared GUI textures retain Oliver's restricted licence; their
provenance is recorded in [docs/SETTINGS_STYLE.md](docs/SETTINGS_STYLE.md).
