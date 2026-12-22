# Keyframe fork

This is [liwwyy/Keyframe](https://github.com/liwwyy/Keyframe), a fork of [awruff/Keyframe](https://github.com/awruff/Keyframe).

## Builds and GitHub Actions

The [Build workflow](.github/workflows/ci.yml) runs on pushes to the fork's `main` branch and pull requests targeting `main`. You can also start it manually from the [Actions tab](https://github.com/liwwyy/Keyframe/actions/workflows/ci.yml).

The Ubuntu runner installs Temurin JDKs 8, 21, and 25, then uses JDK 25 to run `./gradlew build --no-daemon --no-configuration-cache -x detektMain`. Detekt runs separately and reports findings without failing the build while the fork carries inherited lint findings. Branch and pull request builds only run checks.

## Releases

Push a version tag such as `v1.0.0-rc.20` to publish the built mod JARs to GitHub Releases after CI passes. Tags with a version suffix such as `-rc.20` publish as prereleases.
