#!/usr/bin/env python3
"""Run the shipped Timer.java against an in-memory Config; no Android SDK needed."""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest

ROOT = Path(__file__).resolve().parents[1]

CONFIG = r'''
package com.mastergram.extension;
import java.util.*;
class Config {
    static final Map<String, Object> P = new HashMap<>();
    static boolean hardcore;
    static boolean getBlocked(String k, boolean d) { return (Boolean) P.getOrDefault(k, d); }
    static boolean storedBlocked(String k) { return true; }
    static long getLong(String k, long d) { return (Long) P.getOrDefault(k, d); }
    static String getString(String k, String d) { return (String) P.getOrDefault(k, d); }
    static void putBoolean(String k, boolean v) { P.put(k, v); }
    static void putLong(String k, long v) { P.put(k, v); }
    static void putString(String k, String v) { P.put(k, v); }
    static boolean isHardcoreMode() { return hardcore; }
}
'''

HARNESS = r'''
package com.mastergram.extension;
public class Harness {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] args) {
        check(Timer.setEnabled(true) && Timer.setPicked("block_reels", true), "setup");
        Timer.setQuotaMinutes(1);
        check(!Timer.unlocks("block_reels"), "locked before start");
        check(Timer.start() && Timer.unlocks("block_reels"), "unlocked while running");
        check(!Timer.unlocks("block_feed"), "unpicked surface stays locked");
        Config.putLong("timer_since", System.currentTimeMillis() - 61_000L);
        check(Timer.expireIfDone() && !Timer.unlocks("block_reels"), "locked after time runs out");
        check(!Timer.start(), "no second session without a refill");
        Config.hardcore = true;
        check(!Timer.setQuotaMinutes(5) && !Timer.setPicked("block_feed", true), "lock refuses widening");
    }
}
'''


class TimerTests(unittest.TestCase):
    def test_session_unlocks_then_locks_again(self):
        src = ROOT / "extensions/extension/src/main/java/com/mastergram/extension"
        home = os.environ.get("JAVA_HOME")
        tool = lambda name: str(Path(home) / "bin" / name) if home else shutil.which(name)
        with tempfile.TemporaryDirectory() as tmp:
            build = Path(tmp)
            shutil.copy(src / "Timer.java", build)
            (build / "Config.java").write_text(CONFIG)
            (build / "Harness.java").write_text(HARNESS)
            (build / "Settings.java").write_text(
                'package com.mastergram.extension; class Settings { static final String[] SURFACE_KEYS = {"block_reels"}; }')
            subprocess.run([tool("javac"), "-d", tmp, *map(str, build.glob("*.java"))], check=True)
            subprocess.run([tool("java"), "-cp", tmp, "com.mastergram.extension.Harness"], check=True)


if __name__ == "__main__":
    unittest.main()
