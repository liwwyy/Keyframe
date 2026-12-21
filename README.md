# Keyframe fork

This is [liwwyy/Keyframe](https://github.com/liwwyy/Keyframe), a fork of [awruff/Keyframe](https://github.com/awruff/Keyframe).

## Builds and GitHub Actions

The [Build workflow](.github/workflows/ci.yml) runs on pushes to the fork's `main` branch and pull requests targeting `main`. You can also start it manually from the [Actions tab](https://github.com/liwwyy/Keyframe/actions/workflows/ci.yml).

The Ubuntu runner installs Temurin JDKs 8, 21, and 25, then runs `./gradlew build --no-daemon` using JDK 25. Gradle runs the project's build and checks. The workflow has read-only repository access and performs no release or publishing steps.
