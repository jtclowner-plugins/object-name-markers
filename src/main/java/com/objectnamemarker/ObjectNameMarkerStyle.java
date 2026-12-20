package com.objectnamemarker;

import java.awt.Color;
import lombok.Value;

@Value
class ObjectNameMarkerStyle
{
    Color fillColor;
    Color borderColor;

    static ObjectNameMarkerStyle fromRule(ObjectNameMarkerConfig config, ObjectNameMarkerRule rule)
    {
        if (rule.getFillColor() != null)
        {
            return new ObjectNameMarkerStyle(rule.getFillColor(), rule.getBorderColor());
        }
        return fromPreset(config, rule.getPreset());
    }

    static ObjectNameMarkerStyle fromPreset(ObjectNameMarkerConfig config, int preset)
    {
        switch (preset)
        {
            case 2:
                return new ObjectNameMarkerStyle(config.preset2FillColor(), config.preset2BorderColor());
            case 3:
                return new ObjectNameMarkerStyle(config.preset3FillColor(), config.preset3BorderColor());
            default:
                return new ObjectNameMarkerStyle(config.preset1FillColor(), config.preset1BorderColor());
        }
    }
}
