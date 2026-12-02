# The image Takt runs this repository's Linux jobs in (Gradle builds, tests,
# lint): a JDK and the Android SDK packages the build needs, nothing else.
# Takt mounts the checkout at run time, runs as the submitting user, and keeps
# Gradle's caches between jobs itself (GRADLE_USER_HOME=/takt-cache/gradle).
#
# Bump the SDK packages with compileSdk (app/build.gradle.kts) and with the
# build tools Android Gradle Plugin asks for: a job fails if AGP wants one
# that isn't here, since it can't install into this read-only SDK (the
# licenses are accepted; sdkmanager stays in the first stage).
FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:847485bed395e7159821278f62e75615f5ecb3b963d81f39c0cb768af7d96215 AS sdk

# Android SDK Command-line Tools 24.0, from Google's repository2-3.xml.
ARG CMDLINE_TOOLS=17093898
ARG CMDLINE_TOOLS_SHA256=c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3
ENV ANDROID_HOME=/opt/android-sdk

# Google's Linux SDK tools (and AGP's aapt2) are x86-64 only: jobs ask for
# amd64 (takt.yml), and an arm64 machine stops here saying so.
RUN [ "$(uname -m)" = x86_64 ] \
 || { echo "The Android SDK's Linux tools are x86-64 only: run with --feature amd64" >&2; exit 1; }

ADD --checksum=sha256:${CMDLINE_TOOLS_SHA256} \
    https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS}_latest.zip \
    /tmp/cmdline-tools.zip
RUN apt-get update \
 && DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends unzip \
 && mkdir -p "$ANDROID_HOME/cmdline-tools" \
 && unzip -q /tmp/cmdline-tools.zip -d /tmp/cmdline-tools \
 && mv /tmp/cmdline-tools/cmdline-tools "$ANDROID_HOME/cmdline-tools/latest" \
 && (yes || true) | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --licenses > /dev/null \
 && "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install \
      "platforms;android-37.0" \
      "build-tools;36.0.0" \
      "platform-tools" > /dev/null \
 && rm -rf "$ANDROID_HOME/cmdline-tools"

FROM eclipse-temurin:25.0.5.1_2-jdk-noble@sha256:847485bed395e7159821278f62e75615f5ecb3b963d81f39c0cb768af7d96215

ENV ANDROID_HOME=/opt/android-sdk
ENV PATH=$PATH:/opt/android-sdk/platform-tools
COPY --from=sdk /opt/android-sdk /opt/android-sdk
