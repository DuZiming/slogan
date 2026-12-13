#!/bin/bash
S=/opt/android-ndk-r29/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip
F=/mnt/c/Users/admin/Desktop/slogan/.claude/worktrees/compose-tv-ui/player/src/main/jniLibs/armeabi-v7a/libnfs.so
"$S" --strip-unneeded "$F"
ls -la "$F"
