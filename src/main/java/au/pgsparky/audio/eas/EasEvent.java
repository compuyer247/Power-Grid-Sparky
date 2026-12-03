package au.pgsparky.audio.eas;

import org.jetbrains.annotations.Nullable;

public enum EasEvent {
    TOR("TOR", "Tornado Warning", EasAlert.WEATHER, true, 45,
            "At {time}, a severe thunderstorm capable of producing a tornado was located over {area}, moving east. "
                    + "Hazard: tornado. Source: radar indicated rotation. "
                    + "Impact: flying debris will be dangerous to those caught without shelter. Mobile homes will be damaged or destroyed. "
                    + "Damage to roofs, windows and vehicles will occur. "
                    + "Take cover now. Move to a basement or an interior room on the lowest floor of a sturdy building. Avoid windows."),
    SVR("SVR", "Severe Thunderstorm Warning", EasAlert.WEATHER, true, 60,
            "At {time}, a severe thunderstorm was located over {area}, moving east. "
                    + "Hazard: sixty mile per hour wind gusts and quarter size hail. Source: radar indicated. "
                    + "Impact: hail damage to vehicles is expected. Expect wind damage to roofs, siding and trees. "
                    + "For your protection, move to an interior room on the lowest floor of a building. "
                    + "Frequent lightning accompanies this storm. Stay indoors until the storm has passed."),
    FFW("FFW", "Flash Flood Warning", EasAlert.WEATHER, true, 180,
            "At {time}, heavy rain was falling across {area}. Flash flooding is ongoing or expected to begin shortly. "
                    + "Hazard: flash flooding caused by heavy rain. "
                    + "Impact: flooding of small creeks and streams, low lying areas and roads. "
                    + "Move to higher ground now. Do not drive through flooded roads. Most flood deaths occur in vehicles."),
    WSW("WSW", "Winter Storm Warning", EasAlert.WEATHER, true, 720,
            "Heavy snow is expected across {area}. Total snow accumulations of eight to twelve inches are possible. "
                    + "Travel could be very difficult to impossible. Hazardous conditions will impact the morning and evening commute. "
                    + "If you must travel, keep an extra flashlight, food and water in your vehicle in case of an emergency."),
    EVI("EVI", "Evacuation Immediate", EasAlert.FIRE, false, 0,
            "A fire has been reported in this building. Evacuate immediately using the nearest exit. "
                    + "Do not use the elevators. Proceed to your assembly point and wait for further instructions. "
                    + "Do not re-enter the building until told it is safe."),
    RWT("RWT", "Required Weekly Test", EasAlert.TEST, false, 15,
            "This is a test of the Emergency Alert System for {area}. No action is required. "
                    + "If this had been an actual emergency, you would have been told where to tune for news and official information. "
                    + "This concludes this test of the Emergency Alert System.");

    private final String code;
    private final String title;
    private final EasAlert kind;
    private final boolean weatherService;
    private final int minutes;
    private final String body;

    EasEvent(String code, String title, EasAlert kind, boolean weatherService, int minutes, String body) {
        this.code = code;
        this.title = title;
        this.kind = kind;
        this.weatherService = weatherService;
        this.minutes = minutes;
        this.body = body;
    }

    public String code() {
        return code;
    }

    public String title() {
        return title;
    }

    public EasAlert kind() {
        return kind;
    }

    public boolean fromWeatherService() {
        return weatherService;
    }

    public int minutes() {
        return minutes;
    }

    String body() {
        return body;
    }

    @Nullable
    public static EasEvent byCode(String code) {
        for (EasEvent event : values())
            if (event.code.equalsIgnoreCase(code))
                return event;
        return null;
    }
}
