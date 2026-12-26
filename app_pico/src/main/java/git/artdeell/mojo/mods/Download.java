package git.artdeell.mojo.mods;

import java.util.Locale;

/** State of one mod download, shown on its card. Written by the download thread, read by the UI. */
final class Download {
    volatile int percent = -1;   // -1: still looking for the file
    volatile String text = "Tayyorlanmoqda…";
    private String file;
    private long markTime, markBytes, shownAt;
    private double speed;        // bytes per second, smoothed

    /** Returns true when the card should be redrawn (a few times a second at most). */
    boolean update(String fileName, long done, long total, long now) {
        if (!fileName.equals(file)) {   // a library or the mod itself has started
            file = fileName;
            markTime = now;
            markBytes = done;
            speed = 0;
            shownAt = 0;
        }
        if (now - markTime >= 500) {
            double current = (done - markBytes) * 1000.0 / (now - markTime);
            speed = speed == 0 ? current : speed * 0.6 + current * 0.4;
            markTime = now;
            markBytes = done;
        }
        if (now - shownAt < 250 && done < total) return false;
        shownAt = now;
        percent = (int) Math.min(100, done * 100 / Math.max(1, total));
        String line = percent + "% · " + size(done) + " / " + size(total);
        if (speed > 0) line += " · " + size((long) speed) + "/s · " + time((long) Math.ceil((total - done) / speed)) + " qoldi";
        text = line + "\n" + fileName;
        return true;
    }

    private static String size(long bytes) {
        return bytes >= 1024 * 1024 ? String.format(Locale.US, "%.1f MB", bytes / 1048576.0)
                : Math.max(0, bytes / 1024) + " KB";
    }

    private static String time(long seconds) {
        return seconds >= 60 ? seconds / 60 + " daq " + seconds % 60 + " son" : seconds + " son";
    }
}
