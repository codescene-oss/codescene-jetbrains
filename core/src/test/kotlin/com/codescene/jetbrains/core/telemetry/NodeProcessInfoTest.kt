package com.codescene.jetbrains.core.telemetry

import org.junit.Assert.assertEquals
import org.junit.Test

class NodeProcessInfoTest {
    @Test
    fun `JVM os names map to the Node process platform`() {
        mapOf(
            "Windows 11" to "win32",
            "Windows Server 2022" to "win32",
            "Mac OS X" to "darwin",
            "Darwin" to "darwin",
            "Linux" to "linux",
            "FreeBSD" to "freebsd",
            "OpenBSD" to "openbsd",
            "AIX" to "aix",
            "SunOS" to "sunos",
            "Solaris" to "sunos",
            "Plan 9" to "plan_9",
            "" to "unknown",
        ).forEach { (osName, platform) -> assertEquals(osName, platform, nodeProcessPlatform(osName)) }
    }

    @Test
    fun `JVM os arch values map to the Node process arch`() {
        mapOf(
            "amd64" to "x64",
            "x86_64" to "x64",
            "aarch64" to "arm64",
            "arm64" to "arm64",
            "x86" to "ia32",
            "i386" to "ia32",
            "i686" to "ia32",
            "arm" to "arm",
            "armv7l" to "arm",
            "ppc64le" to "ppc64le",
            "" to "unknown",
        ).forEach { (osArch, arch) -> assertEquals(osArch, arch, nodeProcessArch(osArch)) }
    }
}
