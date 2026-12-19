package com.objectnamemarker;

public enum ObjectNameMarkerPreset
{
    ONE(1),
    TWO(2),
    THREE(3);

    private final int number;

    ObjectNameMarkerPreset(int number)
    {
        this.number = number;
    }

    public int getNumber()
    {
        return number;
    }

    @Override
    public String toString()
    {
        return "Preset " + number;
    }
}
