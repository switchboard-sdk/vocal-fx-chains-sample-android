#!/usr/bin/env bash

set -eu

# The Switchboard SDK is now resolved by Gradle from the Synervoz Maven repository (see
# settings.gradle.kts and gradle/libs.versions.toml), pinned to a specific version. There is
# nothing to download here anymore; this script is kept as a no-op so the existing CI Setup stage
# continues to pass.
echo "No setup required: Switchboard SDK is resolved via Gradle from the Synervoz Maven repository."
