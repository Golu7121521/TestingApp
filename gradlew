#!/bin/sh
# Gradle wrapper launcher script for NetPulse Speed Test
# Note: GitHub Actions runs Gradle 8.10.2 directly via gradle/actions/setup-gradle@v4.
# If building locally on a PC without gradle-wrapper.jar, run: gradle wrapper --gradle-version 8.10.2
exec gradle "$@"
