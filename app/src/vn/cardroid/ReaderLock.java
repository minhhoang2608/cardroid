package vn.cardroid;

import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import java.io.IOException;

/**
 * Only one reader at a time, whether started by Shizuku or by adb, and the newest one wins: a reader left behind by a
 * Shizuku or system restart is unknown to Shizuku, so nobody else would ever stop it.
 */
final class ReaderLock {
    private static final String NAME = "cardroid_reader";
    /** Kept in a field: a socket nobody refers to is closed by the garbage collector, and the lock with it. */
    private static LocalServerSocket held;

    private ReaderLock() {
    }

    /** Waits until this process is the only reader. Returns at once when it already is. */
    static void take() throws InterruptedException {
        if (held != null) return;
        while (held == null) {
            try {
                held = new LocalServerSocket(NAME);
            } catch (IOException e) {
                askToLeave();
                // Readers before 1.2.4 do not answer; keep trying.
                Thread.sleep(1_000);
            }
        }
        LocalServerSocket mine = held;
        Thread t = new Thread(() -> leaveWhenAsked(mine), "reader-lock");
        t.setDaemon(true);
        t.start();
    }

    private static void askToLeave() {
        try (LocalSocket s = new LocalSocket()) {
            s.connect(new LocalSocketAddress(NAME));
        } catch (IOException e) {
            // It just left, or does not listen.
        }
    }

    private static void leaveWhenAsked(LocalServerSocket mine) {
        while (true) {
            try (LocalSocket s = mine.accept()) {
                if (ReaderVersion.mayReplace(s.getPeerCredentials().getUid(), android.os.Process.myUid())) {
                    Live.log("a newer reader started, leaving");
                    System.exit(0);
                }
            } catch (IOException e) {
                Live.log("reader lock " + e);
                android.os.SystemClock.sleep(1_000);
            }
        }
    }
}
