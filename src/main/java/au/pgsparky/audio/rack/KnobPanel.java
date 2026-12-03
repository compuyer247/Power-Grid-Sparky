package au.pgsparky.audio.rack;

import net.minecraft.network.chat.Component;

import java.util.List;

public interface KnobPanel {
    record Knob(double cx, double cy, double r) {
        boolean contains(double u, double v) {
            double reach = r + 3;
            return (u - cx) * (u - cx) + (v - cy) * (v - cy) <= reach * reach;
        }
    }

    List<Knob> knobs();

    float knobPosition(int knob);

    Component turnKnob(int knob, int steps);

    default int knobAt(double u, double v) {
        List<Knob> knobs = knobs();
        for (int i = 0; i < knobs.size(); i++)
            if (knobs.get(i).contains(u, v))
                return i;
        return -1;
    }
}
