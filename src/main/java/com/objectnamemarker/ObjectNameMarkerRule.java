package com.objectnamemarker;

import java.awt.Color;
import lombok.Value;

@Value
class ObjectNameMarkerRule
{
    int preset;
    Color fillColor;
    Color borderColor;

    static ObjectNameMarkerRule preset(int preset)
    {
        return new ObjectNameMarkerRule(preset, null, null);
    }

    static ObjectNameMarkerRule colours(Color fillColor, Color borderColor)
    {
        return new ObjectNameMarkerRule(1, fillColor, borderColor);
    }
}
