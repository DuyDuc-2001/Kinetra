#!/usr/bin/env bash
# Source this file from bash; all optional tools stay inside the workspace.
KINETRA_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ -d "$KINETRA_ROOT/.tools/cargo" ]]; then
  export CARGO_HOME="$KINETRA_ROOT/.tools/cargo"
  export RUSTUP_HOME="$KINETRA_ROOT/.tools/rustup"
  export PATH="$CARGO_HOME/bin:$PATH"
fi
if [[ -d "$KINETRA_ROOT/.tools/jdk17" ]]; then
  export JAVA_HOME="$KINETRA_ROOT/.tools/jdk17"
  export PATH="$JAVA_HOME/bin:$PATH"
fi
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-$KINETRA_ROOT/.tools/android-ndk-r27c}"
