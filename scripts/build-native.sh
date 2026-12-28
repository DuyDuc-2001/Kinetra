#!/usr/bin/env bash
set -euo pipefail
source "$(dirname "$0")/env.sh"
cd "$KINETRA_ROOT"
mode="${1:-debug}"
[[ "$mode" == debug || "$mode" == release ]] || { echo 'Use debug or release'; exit 1; }
export PATH="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin:$PATH"
[[ -x "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/clang" ]] || { echo 'Set ANDROID_NDK_HOME to NDK r27c'; exit 1; }
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=aarch64-linux-android26-clang
export CC_aarch64_linux_android=aarch64-linux-android26-clang
export AR_aarch64_linux_android=llvm-ar
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER=x86_64-linux-android26-clang
export CC_x86_64_linux_android=x86_64-linux-android26-clang
export AR_x86_64_linux_android=llvm-ar
flags=()
[[ "$mode" == release ]] && flags+=(--release)
cargo build --manifest-path core/Cargo.toml -p kinetra-core "${flags[@]}"
(cd core && cargo run -p kinetra-bindgen -- generate \
  --library "target/$mode/libkinetra_core.so" --language kotlin \
  --config kinetra-core/uniffi.toml --out-dir ../android/app/src/main/java)
for pair in aarch64-linux-android:arm64-v8a x86_64-linux-android:x86_64; do
  target="${pair%%:*}"; abi="${pair##*:}"
  cargo build --manifest-path core/Cargo.toml -p kinetra-core --target "$target" "${flags[@]}"
  mkdir -p "android/app/src/main/jniLibs/$abi"
  cp "core/target/$target/$mode/libkinetra_core.so" "android/app/src/main/jniLibs/$abi/"
done
