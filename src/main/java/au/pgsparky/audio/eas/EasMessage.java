package au.pgsparky.audio.eas;

import au.pgsparky.audio.GridAudio;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public record EasMessage(EasEvent event, String area, long day, int dayTime) {
    private static final String PREFIX = "eas/";

    private static final double WORDS_PER_SECOND = 2.05;

    private static final double FRAME_SECONDS = 24;

    public ResourceLocation sound() {
        return GridAudio.id(PREFIX + event.code().toLowerCase(Locale.ROOT) + "/" + area + "/" + day + "/" + dayTime);
    }

    @Nullable
    public static EasMessage parse(@Nullable ResourceLocation id) {
        if (id == null || !id.getNamespace().equals(GridAudio.MOD_ID) || !id.getPath().startsWith(PREFIX))
            return null;
        String[] parts = id.getPath().substring(PREFIX.length()).split("/");
        if (parts.length != 4)
            return null;
        EasEvent event = EasEvent.byCode(parts[0]);
        if (event == null || !parts[1].matches("[a-z0-9_]{1,40}"))
            return null;
        try {
            return new EasMessage(event, parts[1], Long.parseLong(parts[2]), Math.floorMod(Integer.parseInt(parts[3]), 24000));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String areaName() {
        StringBuilder name = new StringBuilder();
        for (String word : area.split("_")) {
            if (word.isEmpty())
                continue;
            if (!name.isEmpty())
                name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return name.isEmpty() ? "this area" : name.toString();
    }

    public static String clock(int dayTime) {
        int minutes = (int) ((Math.floorMod(dayTime, 24000) * 60L / 1000 + 6 * 60) % (24 * 60));
        int hour = minutes / 60, minute = minutes % 60;
        int shown = hour % 12 == 0 ? 12 : hour % 12;
        return String.format(Locale.ROOT, "%d:%02d %s", shown, minute, hour < 12 ? "AM" : "PM");
    }

    public String issuedAt() {
        return clock(dayTime);
    }

    public String until() {
        return clock(dayTime + event.minutes() * 1000 / 60);
    }

    public String headline() {
        String text = event.title() + " for " + (event.kind() == EasAlert.FIRE ? "this building" : areaName());
        return event.minutes() > 0 ? text + " until " + until() : text;
    }

    public String script() {
        String intro = switch (event.kind()) {
            case WEATHER -> "The National Weather Service has issued a " + event.title() + " for the following areas: "
                    + areaName() + ". At " + issuedAt() + " on day " + day + ", effective until " + until() + ".";
            case FIRE -> "The building emergency system has issued an " + event.title() + " for this building, at " + issuedAt() + ".";
            case TEST -> "This station has issued a " + event.title() + " for " + areaName() + ", at " + issuedAt() + ".";
        };
        String body = event.body().replace("{area}", areaName()).replace("{time}", issuedAt()).replace("{until}", until());
        return intro + " " + body;
    }

    public int estimatedTicks() {
        int words = SpokenText.of(script()).split("\\s+").length;
        return (int) Math.ceil((FRAME_SECONDS + words / WORDS_PER_SECOND) * 20);
    }
}
