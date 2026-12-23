package vn.cardroid;

/** Version number for the Shizuku reader user service, kept free of android.* so it runs in tests/run.sh. */
final class ReaderVersion {
    private ReaderVersion() {
    }

    /** Whether a process may ask this reader to leave: a reader has the same user, or root when Shizuku runs as root. */
    static boolean mayReplace(int peerUid, int ownUid) {
        return peerUid == ownUid || peerUid == 0;
    }

    /**
     * Shizuku replaces a running daemon only when this number changes, so it mixes the version code with
     * the install time. Same inputs give the same result; the result is always in 1..Integer.MAX_VALUE.
     */
    static int of(long versionCode, long lastUpdateTime) {
        long h = lastUpdateTime * 0x9E3779B97F4A7C15L + versionCode;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (int) ((h >>> 1) % Integer.MAX_VALUE) + 1;
    }
}
