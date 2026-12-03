package au.pgsparky.audio.client;

import au.pgsparky.audio.rack.DeasModule;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.Random;

public final class DeasDisplay {
    public static final int LINES = 6;
    private static final String SPLASH = "DARCY'S ECOSYSTEM";
    private static final String SCRAMBLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    public record Frame(String[] lines, double progress, boolean backlight) {}

    public static Frame frame(DeasModule deas, Level level, long now) {
        String[] lines = {"", "", "", "", "", ""};
        if (!deas.isRunning())
            return new Frame(lines, -1, false);
        if (deas.isBooting(now))
            return bootFrame(lines, (int) (now - deas.bootStart()));
        if (deas.isAlarm()) {
            lines[0] = "AUDIO DISABLED";
            return new Frame(lines, -1, true);
        }

        ItemStack current = deas.current();
        Optional<JukeboxSong> song = DeasModule.songOf(current, level);
        String mode = deas.isPaused() ? "PAUSED" : "PLAYING";
        String annTag = deas.isAnnouncementPlaying() ? " (ANN)" : "";
        lines[3] = "Playlist: " + deas.playlistName();
        lines[5] = "MODE: " + mode + annTag + " | VOL: " + deas.volume() + "/" + DeasModule.MAX_VOLUME;
        int length;
        if (deas.isLibraryTrack()) {
            lines[0] = "Song: " + deas.nowTitle();
            lines[1] = "Artist: " + deas.nowArtist();
            length = deas.nowLength();
        } else if (song.isPresent()) {
            String description = song.get().description().getString();
            int split = description.indexOf(" - ");
            lines[0] = "Song: " + (split >= 0 ? description.substring(split + 3) : description);
            lines[1] = "Artist: " + (split >= 0 ? description.substring(0, split) : "Unknown");
            length = song.get().lengthInTicks();
        } else {
            lines[0] = "No music loaded";
            lines[5] = "VOL: " + deas.volume() + "/" + DeasModule.MAX_VOLUME;
            return new Frame(lines, -1, true);
        }
        int elapsed = Math.min(deas.elapsedTicks(now), length);
        lines[2] = time(elapsed) + "/" + time(length);
        if (!deas.isAnnouncementPlaying())
            lines[4] = "Track " + (deas.trackIndex() + 1) + "/" + Math.max(1, deas.trackCount());
        return new Frame(lines, length > 0 ? elapsed / (double) length : 0, true);
    }

    private static Frame bootFrame(String[] lines, int t) {
        boolean backlight = true;
        if (t < 30) {
            lines[0] = "Initializing hardware...";
            lines[5] = "DEAS Commercial";
        } else if (t < 70) {
            lines[0] = "Loading Drivers...";
        } else if (t < 85) {
            lines[0] = "Drivers Loaded";
        } else if (t < 115) {
            backlight = (t / 4) % 2 == 0;
            lines[0] = backlight ? "Checking display..." : "";
        } else if (t < 130) {
            lines[0] = "Display OK";
        } else if (t < 165) {
            lines[0] = "Checking For Errors";
        } else if (t < 185) {
            lines[0] = "No Errors Found";
        } else if (t < 205) {
            lines[0] = "System Starting" + ".".repeat((t / 7) % 3 + 1);
        } else if (t < 228) {
            Random random = new Random(t / 2);
            double revealed = (t - 205) / 23.0;
            for (int line = 0; line < LINES; line++) {
                StringBuilder text = new StringBuilder();
                for (int i = 0; i < SPLASH.length(); i++)
                    text.append(random.nextDouble() < revealed ? SPLASH.charAt(i) : SCRAMBLE.charAt(random.nextInt(SCRAMBLE.length())));
                lines[line] = text.toString();
            }
        } else {
            lines[2] = SPLASH;
        }
        return new Frame(lines, -1, backlight);
    }

    private static String time(int ticks) {
        int seconds = ticks / 20;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    public static String fit(Font font, String text, int width, long now) {
        if (font.width(text) <= width)
            return text;
        String loop = text + "   ";
        int offset = (int) (now / 6) % loop.length();
        return font.plainSubstrByWidth(loop.substring(offset) + loop, width);
    }

    private DeasDisplay() {}
}
