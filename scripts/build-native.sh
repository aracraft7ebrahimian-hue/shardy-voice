#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TINYASR_DIR="${ROOT_DIR}/native/tinyasr"
JNI_SRC="${ROOT_DIR}/native/jni/tinyasr_jni.c"
OUT_DIR="${ROOT_DIR}/app/src/main/jniLibs/arm64-v8a"
ANDROID_API="${ANDROID_API:-26}"

# Locate Android NDK
if [[ -z "${ANDROID_NDK_HOME:-}" ]]; then
    SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
    if [[ -d "${SDK_DIR}/ndk" ]]; then
        ANDROID_NDK_HOME="$(find "${SDK_DIR}/ndk" -mindepth 1 -maxdepth 1 -type d | sort -V | tail -n 1)"
    fi
fi

if [[ -z "${ANDROID_NDK_HOME:-}" || ! -d "${ANDROID_NDK_HOME}" ]]; then
    echo "ERROR: Android NDK not found. Set ANDROID_NDK_HOME or install NDK under ANDROID_HOME/ndk." >&2
    exit 1
fi

HOST_TAG="linux-x86_64"
if [[ "$(uname -s)" == "Darwin" ]]; then
    HOST_TAG="darwin-x86_64"
fi

TOOLCHAIN="${ANDROID_NDK_HOME}/toolchains/llvm/prebuilt/${HOST_TAG}"
CC="${TOOLCHAIN}/bin/aarch64-linux-android${ANDROID_API}-clang"
AR="${TOOLCHAIN}/bin/llvm-ar"
STRIP="${TOOLCHAIN}/bin/llvm-strip"

if [[ ! -x "${CC}" ]]; then
    echo "ERROR: NDK compiler not found at ${CC}" >&2
    exit 1
fi

echo "==> Using NDK: ${ANDROID_NDK_HOME}"
echo "==> Building tinyasr (aarch64-linux-android, release, c-api)..."

CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER="${CC}" \
CARGO_TARGET_AARCH64_LINUX_ANDROID_AR="${AR}" \
cargo build \
    --manifest-path "${TINYASR_DIR}/Cargo.toml" \
    --release \
    --target aarch64-linux-android \
    --features c-api

LIBTINYASR="${TINYASR_DIR}/target/aarch64-linux-android/release/libtinyasr.a"
if [[ ! -f "${LIBTINYASR}" ]]; then
    echo "ERROR: Expected static library not found at ${LIBTINYASR}" >&2
    exit 1
fi

mkdir -p "${OUT_DIR}"
OUT_SO="${OUT_DIR}/libtinyasr_jni.so"

echo "==> Linking ${OUT_SO}..."
"${CC}" \
    -shared -fPIC -O3 \
    -I"${TINYASR_DIR}/include" \
    "${JNI_SRC}" \
    -Wl,--whole-archive "${LIBTINYASR}" -Wl,--no-whole-archive \
    -Wl,--gc-sections \
    -Wl,-z,max-page-size=16384 \
    -lm -ldl -llog \
    -o "${OUT_SO}"

"${STRIP}" --strip-unneeded "${OUT_SO}"

echo "==> Built native library:"
ls -lh "${OUT_SO}"
file "${OUT_SO}" || true
