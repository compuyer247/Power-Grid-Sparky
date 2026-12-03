package au.pgsparky.config;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class SparkyConfig {
    public static final ModConfigSpec SERVER_SPEC;
    public static final Server SERVER;
    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        Pair<Server, ModConfigSpec> server = new ModConfigSpec.Builder().configure(Server::new);
        SERVER = server.getLeft();
        SERVER_SPEC = server.getRight();

        Pair<Client, ModConfigSpec> client = new ModConfigSpec.Builder().configure(Client::new);
        CLIENT = client.getLeft();
        CLIENT_SPEC = client.getRight();
    }

    public static final class Server {
        public final ModConfigSpec.DoubleValue strikeVoltage;
        public final ModConfigSpec.DoubleValue sustainVoltage;
        public final ModConfigSpec.DoubleValue dimVoltage;
        public final ModConfigSpec.DoubleValue burnoutVoltage;
        public final ModConfigSpec.BooleanValue instantStart;
        public final ModConfigSpec.IntValue minPreheatTicks;
        public final ModConfigSpec.IntValue maxPreheatTicks;
        public final ModConfigSpec.IntValue minFailedStrikes;
        public final ModConfigSpec.IntValue maxFailedStrikes;
        public final ModConfigSpec.BooleanValue coldStartPenalty;
        public final ModConfigSpec.DoubleValue wearPerStart;
        public final ModConfigSpec.BooleanValue agedTubeFlicker;
        public final ModConfigSpec.DoubleValue agedFlickerChance;
        public final ModConfigSpec.IntValue projectionRange;
        public final ModConfigSpec.DoubleValue effectsVolume;
        public final ModConfigSpec.DoubleValue startupVolume;
        public final ModConfigSpec.BooleanValue tubesFitOtherFixtures;
        public final ModConfigSpec.DoubleValue ledRegulateVoltage;
        public final ModConfigSpec.DoubleValue ledCutoutVoltage;
        public final ModConfigSpec.DoubleValue ledOverVoltage;
        public final ModConfigSpec.IntValue ledMaxStartDelay;

        Server(ModConfigSpec.Builder builder) {
            builder.comment("Fluorescent tube electrical behaviour. Voltages are fractions of the tube's 120 V rating.")
                    .push("tube");
            strikeVoltage = builder
                    .comment("Supply needed for the ballast to strike the arc and light the tube.",
                            "Between this and sustainVoltage the starter keeps trying and the tube blinks, like a real lamp on a weak supply.")
                    .defineInRange("strikeVoltage", 0.85, 0.1, 2.0);
            sustainVoltage = builder
                    .comment("Below this the arc drops out and the tube goes dark.")
                    .defineInRange("sustainVoltage", 0.65, 0.05, 2.0);
            dimVoltage = builder
                    .comment("A lit tube below this supply gives reduced light (light level 10 instead of 15).")
                    .defineInRange("dimVoltage", 0.9, 0.05, 2.0);
            burnoutVoltage = builder
                    .comment("Sustained supply above this burns tubes out (each tube has its own slight tolerance).",
                            "Twice the rating kills them almost instantly.")
                    .defineInRange("burnoutVoltage", 1.35, 1.0, 10.0);
            builder.pop();

            builder.comment("Start-up sequence of a preheat (glow starter) ballast. Every tube draws its own numbers.").push("startup");
            instantStart = builder
                    .comment("Skip the preheat and flicker and switch on immediately, like an electronic ballast.")
                    .define("instantStart", false);
            minPreheatTicks = builder
                    .comment("Shortest time the cathodes glow before the first strike, in ticks (worn tubes add more).")
                    .defineInRange("minPreheatTicks", 8, 1, 200);
            maxPreheatTicks = builder
                    .comment("Longest time the cathodes glow before the first strike, in ticks (worn tubes add more).")
                    .defineInRange("maxPreheatTicks", 22, 1, 400);
            minFailedStrikes = builder
                    .comment("Fewest failed strikes (blinks) a new tube makes before it catches.")
                    .defineInRange("minFailedStrikes", 0, 0, 20);
            maxFailedStrikes = builder
                    .comment("Most failed strikes a new tube makes before it catches. Worn tubes and cold biomes add more.")
                    .defineInRange("maxFailedStrikes", 2, 0, 20);
            coldStartPenalty = builder
                    .comment("Tubes in cold biomes need extra attempts to start, like real ones.")
                    .define("coldStartPenalty", true);
            builder.pop();

            builder.comment("Tubes run down: every start wears them a little.").push("wear");
            wearPerStart = builder
                    .comment("How much a tube wears every time it starts (1.0 = worn out). Shown in the tube's tooltip.",
                            "Worn tubes take more tries to start; dead ones barely start at all. 0 disables wear.")
                    .defineInRange("wearPerStart", 0.002, 0.0, 1.0);
            agedTubeFlicker = builder
                    .comment("Let old tubes (wear above 75%) randomly flicker while they are on.")
                    .define("agedTubeFlicker", true);
            agedFlickerChance = builder
                    .comment("Per-tick chance that a fully worn, lit tube flickers. Scales down with less wear.")
                    .defineInRange("agedFlickerChance", 0.004, 0.0, 1.0);
            builder.pop();

            builder.comment("Fixtures hung from a ceiling (Fluorescent Light and Fluorescent Strip Light), not the ceiling-tile ones.")
                    .push("hanging_lights");
            projectionRange = builder
                    .comment("How many blocks below a lit hanging light its light reaches, by placing invisible",
                            "light sources down to the floor like Power Grid's Factory Light. 0 turns this off.")
                    .defineInRange("projectionRange", 16, 0, 64);
            builder.pop();

            builder.push("sound");
            effectsVolume = builder
                    .comment("Multiplier for every switching sound: starter clicks, strike pings, flicker buzz, burnouts,",
                            "LED clicks and protection trips (already quiet at 1.0).")
                    .defineInRange("effectsVolume", 1.0, 0.0, 4.0);
            startupVolume = builder
                    .comment("Extra multiplier for just the start-up sounds - fluorescent starter clicks, failed-strike pings",
                            "and strikes, and the LED driver click. They are kept down low by default; raise this to hear them more.")
                    .defineInRange("startupVolume", 1.0, 0.0, 4.0);
            builder.pop();

            builder.comment("LED panels (surface and ceiling tile). They have no tube: each panel has its own driver.",
                    "Voltages are fractions of the 120 V rating.").push("led");
            ledRegulateVoltage = builder
                    .comment("At or above this the driver holds the panel at full brightness, however much the supply wanders.")
                    .defineInRange("regulateVoltage", 0.75, 0.05, 2.0);
            ledCutoutVoltage = builder
                    .comment("Below this the driver gives up and the panel goes dark. Between this and regulateVoltage",
                            "the driver can't keep up and the panel dims.")
                    .defineInRange("cutoutVoltage", 0.55, 0.05, 2.0);
            ledOverVoltage = builder
                    .comment("Above this the driver's over-voltage protection trips: the panel goes dark and blinks",
                            "about once a second (hiccup mode) until the supply comes back down. LEDs don't burn out.")
                    .defineInRange("overVoltage", 1.4, 1.0, 10.0);
            ledMaxStartDelay = builder
                    .comment("Each driver waits a random 2..this many ticks before lighting, so a room of panels pops on slightly out of step.")
                    .defineInRange("maxStartDelay", 8, 2, 100);
            builder.pop();

            builder.push("compatibility");
            tubesFitOtherFixtures = builder
                    .comment("Allow fluorescent tubes in Power Grid's bulb fixtures (light fixture, factory light, ceiling lamp).",
                            "They show as a compact twin tube there.")
                    .define("tubesFitOtherFixtures", false);
            builder.pop();
        }
    }

    public static final class Client {
        public final ModConfigSpec.DoubleValue humVolume;
        public final ModConfigSpec.IntValue humMaxSources;
        public final ModConfigSpec.DoubleValue humRange;
        public final ModConfigSpec.BooleanValue glow;
        public final ModConfigSpec.BooleanValue flicker;
        public final ModConfigSpec.DoubleValue ledWhineVolume;
        public final ModConfigSpec.BooleanValue ledColourVariation;

        Client(ModConfigSpec.Builder builder) {
            builder.push("hum");
            humVolume = builder
                    .comment("Ballast hum volume multiplier (0 disables it). Each tube's hum is deliberately barely audible at 1.0.")
                    .defineInRange("humVolume", 1.0, 0.0, 5.0);
            humMaxSources = builder
                    .comment("How many of the nearest lit tubes hum at once. Each is slightly detuned, so they beat against each other.")
                    .defineInRange("humMaxSources", 6, 0, 32);
            humRange = builder
                    .comment("Tubes further away than this (in blocks) are not considered for humming.")
                    .defineInRange("humRange", 12.0, 1.0, 32.0);
            builder.pop();

            builder.push("rendering");
            glow = builder
                    .comment("Render the soft glow around lit tubes.")
                    .define("glow", true);
            flicker = builder
                    .comment("Animate warm-up and afterglow on the glow. The start-up sequence itself always plays.")
                    .define("flicker", true);
            builder.pop();

            builder.push("led");
            ledWhineVolume = builder
                    .comment("Volume of an LED driver's high coil whine, relative to a fluorescent hum (0 turns it off).",
                            "It's even quieter than the hum on purpose.")
                    .defineInRange("whineVolume", 0.4, 0.0, 5.0);
            ledColourVariation = builder
                    .comment("Panels from different batches are slightly different whites (a little cooler or warmer).")
                    .define("colourVariation", true);
            builder.pop();
        }
    }

    public static double get(ModConfigSpec.DoubleValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    public static int get(ModConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    public static boolean get(ModConfigSpec.BooleanValue value) {
        try {
            return value.get();
        } catch (IllegalStateException e) {
            return value.getDefault();
        }
    }

    private SparkyConfig() {}
}
